package com.teleconsult.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import com.teleconsult.platform.security.JwksCache;
import com.teleconsult.platform.security.PlatformSecurityProperties;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Liste des medecins a verifier, reservee a l'administration. Contrat :
 * contracts/http/doctor/doctor-verification-page.schema.json.
 */
@Testcontainers
@Import(DoctorVerificationListIT.JwksTestConfig.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.security.mfa-required=true"
    })
class DoctorVerificationListIT {

  private static final String LIST = "/api/admin/doctors";
  private static final String PENDING = LIST + "?status=PENDING_REVIEW&page=0&size=20";
  private static final RSAKey SIGNING_KEY = generateKey();

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  @Container @ServiceConnection
  static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.0");

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();
  private final HttpClient http = HttpClient.newHttpClient();

  @Value("${local.server.port}")
  private int port;

  @Autowired private JsonMapper json;
  @Autowired private JdbcClient jdbc;
  @Autowired private PlatformSecurityProperties security;

  @BeforeEach
  void prepareLesFiches() {
    jdbc.sql("DELETE FROM doctor_profiles WHERE license_number LIKE 'LISTE-%'").update();
    insert("Dr Liste C", "LISTE-C", "PENDING_REVIEW");
    insert("Dr Liste A", "LISTE-A", "PENDING_REVIEW");
    insert("Dr Liste B", "LISTE-B", "PENDING_REVIEW");
    insert("Dr Liste Refus", "LISTE-R", "REJECTED");
  }

  @Test
  void refuseSansJeton() throws Exception {
    assertProblem(get(PENDING, null), 401, "COMMON_UNAUTHORIZED");
  }

  @ParameterizedTest
  @ValueSource(strings = {"PATIENT", "DOCTOR"})
  void refuseLesAutresRoles(String role) throws Exception {
    assertProblem(get(PENDING, token(role, true)), 403, "COMMON_FORBIDDEN");
  }

  @Test
  void refuseUnAdminSansMfa() throws Exception {
    assertProblem(get(PENDING, token("ADMIN", false)), 403, "COMMON_MFA_REQUIRED");
  }

  @Test
  void rendAUnAdminLesMedecinsDuStatutDemandeTriesParNom() throws Exception {
    JsonNode page = page(PENDING);
    assertThat(names(page)).containsExactly("Dr Liste A", "Dr Liste B", "Dr Liste C");
    assertThat(page.get("totalElements").asInt()).isEqualTo(3);
    assertThat(page.get("content").get(0).get("licenseNumber").asString()).isEqualTo("LISTE-A");

    assertThat(names(page(LIST + "?status=REJECTED"))).containsExactly("Dr Liste Refus");
  }

  @Test
  void rendTousLesStatutsSansFiltre() throws Exception {
    assertThat(names(page(LIST))).contains("Dr Liste A", "Dr Liste Refus", "Dr Amina Benali");
  }

  @Test
  void decoupeEnPages() throws Exception {
    JsonNode second = page(LIST + "?status=PENDING_REVIEW&page=1&size=2");
    assertThat(names(second)).containsExactly("Dr Liste C");
    assertThat(second.get("page").asInt()).isEqualTo(1);
    assertThat(second.get("size").asInt()).isEqualTo(2);
    assertThat(second.get("totalElements").asInt()).isEqualTo(3);
  }

  @ParameterizedTest
  @ValueSource(strings = {"status=INCONNU", "page=-1", "size=0", "size=101"})
  void refuseUnParametreInvalide(String query) throws Exception {
    assertProblem(get(LIST + "?" + query, token("ADMIN", true)), 400, "COMMON_VALIDATION_FAILED");
  }

  private void insert(String name, String license, String status) {
    jdbc.sql(
            """
            INSERT INTO doctor_profiles (id, display_name, license_number, consultation_mode,
              slot_duration_minutes, timezone, verification_status)
            VALUES (?, ?, ?, 'VIDEO', 30, 'Africa/Casablanca', ?)
            """)
        .params(UUID.randomUUID(), name, license, status)
        .update();
  }

  private JsonNode page(String path) throws Exception {
    HttpResponse<String> response = get(path, token("ADMIN", true));
    assertThat(response.statusCode()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-verification-page.schema.json", response.body());
    return json.readTree(response.body());
  }

  private static List<String> names(JsonNode page) {
    List<String> names = new ArrayList<>();
    page.get("content").forEach(doctor -> names.add(doctor.get("displayName").asString()));
    return names;
  }

  private void assertProblem(HttpResponse<String> response, int status, String code) {
    assertThat(response.statusCode()).isEqualTo(status);
    contracts.assertValid("http/problem-detail.schema.json", response.body());
    assertThat(json.readTree(response.body()).get("code").asString()).isEqualTo(code);
  }

  private HttpResponse<String> get(String path, String bearerToken) throws Exception {
    String host = InetAddress.getLoopbackAddress().getHostAddress();
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://" + host + ":" + port + path));
    if (bearerToken != null) {
      request.header("Authorization", "Bearer " + bearerToken);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private String token(String role, boolean mfa) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(UUID.randomUUID().toString())
            .issuer(security.issuer())
            .audience(security.audience())
            .issueTime(Date.from(now.minusSeconds(10)))
            .expirationTime(Date.from(now.plusSeconds(300)))
            .jwtID(UUID.randomUUID().toString())
            .claim("roles", List.of(role))
            .claim("mfa", mfa)
            .build();
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(SIGNING_KEY.getKeyID()).build(),
            claims);
    jwt.sign(new RSASSASigner(SIGNING_KEY.toRSAPrivateKey()));
    return jwt.serialize();
  }

  private static RSAKey generateKey() {
    try {
      return new RSAKeyGenerator(2048)
          .keyID("doctor-liste-it-key")
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .generate();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  @TestConfiguration
  static class JwksTestConfig {
    @Bean
    JwksCache jwksCache() {
      String jwks = new JWKSet(SIGNING_KEY.toPublicJWK()).toString();
      return new JwksCache(() -> jwks, Duration.ofMinutes(5), Clock.systemUTC());
    }
  }
}
