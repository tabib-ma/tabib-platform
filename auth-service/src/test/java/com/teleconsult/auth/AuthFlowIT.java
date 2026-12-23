package com.teleconsult.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.SignedJWT;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.keys.service.SigningKeyService;
import com.teleconsult.auth.login.service.AccessTokenService;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Inscription, connexion et sessions sur un vrai PostgreSQL (AU-R). Contrats : http/auth/. */
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.security.mfa-required=false"
    })
class AuthFlowIT {

  private static final String PASSWORD = "Correct-Horse-42";

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();
  private final HttpClient http = HttpClient.newHttpClient();
  private final String email = "user-" + UUID.randomUUID() + "@example.ma";

  @Value("${local.server.port}")
  private int port;

  @Autowired private JsonMapper json;
  @Autowired private JdbcClient jdbc;
  @Autowired private UserAccountRepository users;
  @Autowired private AccessTokenService accessTokens;
  @Autowired private SigningKeyService keys;
  @Autowired private JwtEncoder encoder;

  @Test
  void inscritEtPublieUserRegisteredSansMotDePasse(CapturedOutput logs) throws Exception {
    Reply created = register(PASSWORD, "DOCTOR");

    assertThat(created.status()).isEqualTo(201);
    contracts.assertValid("http/auth/user-profile.schema.json", created.body());
    String id = created.json().get("id").asString();
    List<String> events =
        jdbc.sql("SELECT payload FROM outbox WHERE topic = 'user-events' AND message_key = ?")
            .param(id)
            .query(String.class)
            .list();
    assertThat(events).hasSize(1);
    contracts.assertValid("events/user-event.schema.json", events.getFirst());
    assertThat(events.getFirst()).contains("USER_REGISTERED").doesNotContain(PASSWORD);

    Reply session = login(PASSWORD);
    assertThat(logs.getAll())
        .doesNotContain(PASSWORD, session.cookie(), session.json().get("accessToken").asString());
  }

  @Test
  void refuseUneInscriptionInvalideAvecLeCodeDuContrat() throws Exception {
    assertProblem(register("court", "PATIENT"), 400, "COMMON_VALIDATION_FAILED");
    assertProblem(register(PASSWORD, "ADMIN"), 400, "COMMON_VALIDATION_FAILED");
    assertProblem(register("é".repeat(40), "PATIENT"), 422, "AUTH_WEAK_PASSWORD");
    assertThat(register(PASSWORD, "PATIENT").status()).isEqualTo(201);
    assertProblem(register(PASSWORD, "PATIENT"), 409, "AUTH_EMAIL_TAKEN");
  }

  @Test
  void emetUnJetonConformeVerifiableAvecLeJwks() throws Exception {
    register(PASSWORD, "PATIENT");
    Reply session = login(PASSWORD);

    assertThat(session.status()).isEqualTo(200);
    contracts.assertValid("http/auth/login-response.schema.json", session.body());
    Reply jwks = send("GET", "/.well-known/jwks.json", null, null, null);
    contracts.assertValid("http/auth/jwks.schema.json", jwks.body());
    String token = session.json().get("accessToken").asString();
    SignedJWT jwt = SignedJWT.parse(token);
    var key = JWKSet.parse(jwks.body()).getKeyByKeyId(jwt.getHeader().getKeyID()).toRSAKey();
    assertThat(jwt.verify(new RSASSAVerifier(key))).isTrue();
    contracts.assertValid("http/auth/jwt-claims.schema.json", jwt.getPayload().toString());

    Reply me = send("GET", "/api/auth/me", null, token, null);
    assertThat(me.json().get("email").asString()).isEqualTo(email);
  }

  @Test
  void refuseUnJetonMfaOuUneAutreAudience() throws Exception {
    String id = register(PASSWORD, "PATIENT").json().get("id").asString();

    String mfaToken = accessTokens.issueMfaToken(UUID.fromString(id));
    assertThat(send("GET", "/api/auth/me", null, mfaToken, null).status()).isEqualTo(401);
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(id)
            .issuer("https://tabib.ma/auth")
            .audience(List.of("autre-api"))
            .issuedAt(now)
            .expiresAt(now.plusSeconds(60))
            .claim("roles", List.of("PATIENT"))
            .claim("mfa", false)
            .build();
    JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keys.activeKid()).build();
    String foreign = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    assertThat(send("GET", "/api/auth/me", null, foreign, null).status()).isEqualTo(401);
  }

  @Test
  void bloqueApresCinqEchecsSansRevelerLExistenceDuCompte() throws Exception {
    Reply unknown = login("Mauvais-Mot-1234");
    register(PASSWORD, "PATIENT");
    for (int i = 0; i < 4; i++) {
      Reply wrong = login("Mauvais-Mot-1234");
      assertProblem(wrong, 401, "AUTH_INVALID_CREDENTIALS");
      assertThat(wrong.json().get("detail")).isEqualTo(unknown.json().get("detail"));
    }
    assertProblem(login(PASSWORD), 429, "AUTH_ACCOUNT_LOCKED");
  }

  @Test
  void revoqueLaFamilleQuandUnRefreshEstReutilise() throws Exception {
    register(PASSWORD, "PATIENT");
    String first = login(PASSWORD).cookie();
    String second = refresh(first).cookie();

    assertProblem(refresh(first), 401, "AUTH_REFRESH_REUSED");
    assertThat(refresh(second).status()).isEqualTo(401);
  }

  @Test
  void refuseLeRefreshDUnCompteDesactive() throws Exception {
    register(PASSWORD, "PATIENT");
    String cookie = login(PASSWORD).cookie();
    UserAccount user = users.findByEmail(email).orElseThrow();
    user.changeStatus(UserStatus.DISABLED);
    users.save(user);

    assertProblem(refresh(cookie), 401, "AUTH_REFRESH_INVALID");
    assertProblem(login(PASSWORD), 401, "AUTH_INVALID_CREDENTIALS");
  }

  /** Le navigateur n'envoie pas le cookie à /logout : son chemin est /api/auth/refresh. */
  @Test
  void revoqueLesSessionsALaDeconnexionSansCookie() throws Exception {
    register(PASSWORD, "PATIENT");
    Reply session = login(PASSWORD);
    String token = session.json().get("accessToken").asString();

    assertThat(send("POST", "/api/auth/logout", null, token, null).status()).isEqualTo(204);
    assertThat(refresh(session.cookie()).status()).isEqualTo(401);
  }

  private void assertProblem(Reply reply, int status, String code) throws IOException {
    assertThat(reply.status()).isEqualTo(status);
    contracts.assertValid("http/problem-detail.schema.json", reply.body());
    assertThat(reply.json().get("code").asString()).isEqualTo(code);
  }

  private Reply register(String password, String role) throws Exception {
    Map<String, String> body =
        Map.of(
            "email",
            email,
            "password",
            password,
            "firstName",
            "Amina",
            "lastName",
            "Idrissi",
            "phone",
            "+212600000000",
            "role",
            role);
    return send("POST", "/api/auth/register", body, null, null);
  }

  private Reply login(String password) throws Exception {
    Map<String, String> body = Map.of("email", email, "password", password);
    return send("POST", "/api/auth/login", body, null, null);
  }

  private Reply refresh(String cookie) throws Exception {
    return send("POST", "/api/auth/refresh", null, null, cookie);
  }

  private Reply send(String method, String path, Object body, String token, String cookie)
      throws Exception {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    if (cookie != null) {
      request.header("Cookie", "refresh_token=" + cookie);
    }
    HttpResponse<String> response =
        http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    String setCookie = response.headers().firstValue("Set-Cookie").orElse("=;");
    String value = setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';'));
    return new Reply(response.statusCode(), response.body(), value, json);
  }

  private record Reply(int status, String body, String cookie, JsonMapper mapper) {
    JsonNode json() {
      return mapper.readTree(body);
    }
  }
}
