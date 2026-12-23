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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Tests d'integration doctor-service sur PostgreSQL et Kafka. Contrats : http/doctor/, events/. */
@Testcontainers
@Import(DoctorFlowIT.JwksTestConfig.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "spring.kafka.consumer.auto-offset-reset=earliest",
      "spring.kafka.consumer.properties.metadata.max.age.ms=1000",
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.security.mfa-required=true"
    })
class DoctorFlowIT {

  private static final String ISSUER = "https://tabib.ma/auth";
  private static final String AUDIENCE = "tabib-api";
  private static final ZoneId CASABLANCA = ZoneId.of("Africa/Casablanca");
  private static final RSAKey SIGNING_KEY = generateKey();
  private static final UUID ADMIN_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
  private static final UUID PATIENT_ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
  private static final UUID SEEDED_DOCTOR_ID =
      UUID.fromString("11111111-1111-1111-1111-111111111111");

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
  @Autowired private KafkaTemplate<String, String> kafka;

  @Test
  void consommeUserRegisteredPourDoctorIgnorePatientEtRejeu() throws Exception {
    UUID doctorId = UUID.randomUUID();
    UUID eventId = UUID.randomUUID();
    publishUserEvent(eventId, doctorId, "Dr Initial", "DOCTOR");
    awaitProcessed(eventId);

    Reply me = send("GET", "/api/doctors/me", null, token(doctorId, "DOCTOR", false));
    assertThat(me.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-me.schema.json", me.body());
    assertThat(me.json().get("id").asString()).isEqualTo(doctorId.toString());
    assertThat(me.json().get("displayName").asString()).isEqualTo("Dr Initial");
    assertThat(me.json().get("licenseNumber").asString()).isEqualTo("A-COMPLETER");
    assertThat(me.json().get("consultationMode").asString()).isEqualTo("VIDEO");
    assertThat(me.json().get("slotDurationMinutes").asInt()).isEqualTo(30);
    assertThat(me.json().get("verificationStatus").asString()).isEqualTo("PENDING_REVIEW");

    String timezone =
        jdbc.sql("SELECT timezone FROM doctor_profiles WHERE id = ?")
            .param(doctorId)
            .query(String.class)
            .single();
    assertThat(timezone).isEqualTo("Africa/Casablanca");
    assertProblem(send("GET", "/api/doctors/" + doctorId, null, null), 404, "DOC_NOT_FOUND");

    updateProfile(doctorId, "Dr Modifie", "LIC-MOD1", List.of("CARDIOLOGY"));
    publishUserEvent(eventId, doctorId, "Dr Initial", "DOCTOR");

    UUID patientUserId = UUID.randomUUID();
    UUID patientEventId = UUID.randomUUID();
    publishUserEvent(patientEventId, patientUserId, "Patient Test", "PATIENT");
    awaitProcessed(patientEventId);

    Reply afterReplay = send("GET", "/api/doctors/me", null, token(doctorId, "DOCTOR", false));
    assertThat(afterReplay.json().get("displayName").asString()).isEqualTo("Dr Modifie");
    long patientCount =
        jdbc.sql("SELECT count(*) FROM doctor_profiles WHERE id = ?")
            .param(patientUserId)
            .query(Long.class)
            .single();
    assertThat(patientCount).isZero();
    long eventCount =
        jdbc.sql("SELECT count(*) FROM processed_events WHERE event_id = ?")
            .param(eventId)
            .query(Long.class)
            .single();
    assertThat(eventCount).isEqualTo(1);
  }

  @Test
  void appliqueSecuriteRolesEtMfaEnProblemJson() throws Exception {
    assertProblem(send("GET", "/api/doctors/me", null, null), 401, "COMMON_UNAUTHORIZED");
    String patientToken = token(PATIENT_ID, "PATIENT", false);
    assertProblem(send("GET", "/api/doctors/me", null, patientToken), 403, "COMMON_FORBIDDEN");
    assertProblem(
        send(
            "PUT",
            "/api/doctors/me",
            profileBody("Dr X", "LIC-9999", List.of("CARDIOLOGY")),
            patientToken),
        403,
        "COMMON_FORBIDDEN");
    assertProblem(
        send("GET", "/api/doctors/me/schedule", null, patientToken), 403, "COMMON_FORBIDDEN");

    String doctorToken = token(SEEDED_DOCTOR_ID, "DOCTOR", true);
    Map<String, Object> specBody = Map.of("code", "IMMUNOLOGY", "name", "Immunologie");
    assertProblem(
        send("POST", "/api/admin/specialties", specBody, doctorToken), 403, "COMMON_FORBIDDEN");
    assertProblem(
        send("DELETE", "/api/admin/specialties/PEDIATRICS", null, doctorToken),
        403,
        "COMMON_FORBIDDEN");
    assertProblem(
        send(
            "PATCH",
            "/api/admin/doctors/" + SEEDED_DOCTOR_ID + "/verification",
            Map.of("status", "VERIFIED"),
            doctorToken),
        403,
        "COMMON_FORBIDDEN");

    String adminNoMfa = token(ADMIN_ID, "ADMIN", false);
    assertProblem(
        send("POST", "/api/admin/specialties", specBody, adminNoMfa), 403, "COMMON_MFA_REQUIRED");
    assertProblem(
        send("PUT", "/api/admin/specialties/PEDIATRICS", specBody, adminNoMfa),
        403,
        "COMMON_MFA_REQUIRED");
    assertProblem(
        send("DELETE", "/api/admin/specialties/PEDIATRICS", null, adminNoMfa),
        403,
        "COMMON_MFA_REQUIRED");
    assertProblem(
        send(
            "PATCH",
            "/api/admin/doctors/" + SEEDED_DOCTOR_ID + "/verification",
            Map.of("status", "VERIFIED"),
            adminNoMfa),
        403,
        "COMMON_MFA_REQUIRED");

    assertThat(send("GET", "/api/doctors", null, null).status()).isEqualTo(200);
    assertThat(send("GET", "/api/specialties", null, null).status()).isEqualTo(200);
  }

  @Test
  void creeCompleteEtValideUnMedecinAvecCorpsDoctorMe() throws Exception {
    UUID doctorId = registerDoctor("Dr Validation");
    Reply updated = updateProfile(doctorId, "Dr Validation", "LIC-VAL1", List.of("PEDIATRICS"));
    assertThat(updated.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-me.schema.json", updated.body());

    String adminToken = token(ADMIN_ID, "ADMIN", true);
    Reply rejected =
        send(
            "PATCH",
            "/api/admin/doctors/" + doctorId + "/verification",
            Map.of("status", "REJECTED", "comment", "Piece manquante"),
            adminToken);
    assertThat(rejected.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-me.schema.json", rejected.body());
    assertThat(rejected.json().get("verificationStatus").asString()).isEqualTo("REJECTED");

    Reply resubmitted = updateProfile(doctorId, "Dr Validation", "LIC-VAL2", List.of("PEDIATRICS"));
    assertThat(resubmitted.json().get("verificationStatus").asString()).isEqualTo("PENDING_REVIEW");

    Reply verified =
        send(
            "PATCH",
            "/api/admin/doctors/" + doctorId + "/verification",
            Map.of("status", "VERIFIED"),
            adminToken);
    assertThat(verified.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-me.schema.json", verified.body());
    assertThat(verified.json().get("verificationStatus").asString()).isEqualTo("VERIFIED");

    Reply pub = send("GET", "/api/doctors/" + doctorId, null, null);
    assertThat(pub.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-profile.schema.json", pub.body());
    assertThat(pub.json().has("licenseNumber")).isFalse();
    assertThat(pub.json().has("verificationStatus")).isFalse();
  }

  @Test
  void gereCreationMiseAJourEtSuppressionDesSpecialites() throws Exception {
    Reply list = send("GET", "/api/specialties", null, null);
    assertThat(list.status()).isEqualTo(200);
    for (JsonNode item : list.json()) {
      contracts.assertValid("http/doctor/specialty.schema.json", item.toString());
    }

    String adminToken = token(ADMIN_ID, "ADMIN", true);
    Reply created =
        send(
            "POST",
            "/api/admin/specialties",
            Map.of("code", "NEUROLOGY", "name", "Neurologie"),
            adminToken);
    assertThat(created.status()).isEqualTo(201);
    contracts.assertValid("http/doctor/specialty.schema.json", created.body());

    Reply updated =
        send(
            "PUT",
            "/api/admin/specialties/NEUROLOGY",
            Map.of("code", "NEUROLOGY", "name", "Neurologie adulte", "active", true),
            adminToken);
    assertThat(updated.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/specialty.schema.json", updated.body());

    assertThat(send("DELETE", "/api/admin/specialties/NEUROLOGY", null, adminToken).status())
        .isEqualTo(204);
    assertProblem(
        send("DELETE", "/api/admin/specialties/NEUROLOGY", null, adminToken), 404, "DOC_NOT_FOUND");
    assertProblem(
        send("DELETE", "/api/admin/specialties/CARDIOLOGY", null, adminToken),
        409,
        "DOC_SPECIALTY_IN_USE");
  }

  @Test
  void trieLaRecherchePagineeParNomPuisId() throws Exception {
    UUID id2 = UUID.fromString("00000000-0000-4000-8000-000000000002");
    UUID id1 = UUID.fromString("00000000-0000-4000-8000-000000000001");
    registerAndVerify(id2, "Dr Aaa Homonyme", "LIC-HOM2", "DERMATOLOGY");
    registerAndVerify(id1, "Dr Aaa Homonyme", "LIC-HOM1", "DERMATOLOGY");

    Reply page0 = send("GET", "/api/doctors?page=0&size=2", null, null);
    assertThat(page0.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-page.schema.json", page0.body());
    assertThat(page0.json().get("content")).hasSize(2);
    assertThat(page0.json().get("content").get(0).get("id").asString()).isEqualTo(id1.toString());
    assertThat(page0.json().get("content").get(1).get("id").asString()).isEqualTo(id2.toString());

    Reply page1 = send("GET", "/api/doctors?page=1&size=2", null, null);
    assertThat(page1.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-page.schema.json", page1.body());
    assertThat(page1.json().get("content")).isNotEmpty();
    assertThat(page1.json().get("content").get(0).get("displayName").asString())
        .isGreaterThan("Dr Aaa Homonyme");
    assertThat(page1.json().get("content").get(0).get("id").asString())
        .isNotIn(id1.toString(), id2.toString());

    Reply filtered = send("GET", "/api/doctors?specialty=CARDIOLOGY", null, null);
    assertThat(filtered.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/doctor-page.schema.json", filtered.body());
    for (JsonNode card : filtered.json().get("content")) {
      assertThat(card.get("specialties").toString()).contains("CARDIOLOGY");
    }
  }

  @Test
  void gereHoraireAbsenceEtCreneauxAvecLimite14Jours() throws Exception {
    UUID doctorId = UUID.randomUUID();
    registerAndVerify(doctorId, "Dr Agenda", "LIC-AGD1", "GENERAL_MEDICINE");
    String doctorToken = token(doctorId, "DOCTOR", false);

    Map<String, Object> scheduleReq =
        Map.of(
            "timezone",
            "Africa/Casablanca",
            "slotDurationMinutes",
            30,
            "weeklySlots",
            List.of(Map.of("dayOfWeek", "MONDAY", "start", "09:00", "end", "11:00")));
    Reply saved = send("PUT", "/api/doctors/me/schedule", scheduleReq, doctorToken);
    assertThat(saved.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/schedule.schema.json", saved.body());
    assertThat(saved.json().get("version").asLong()).isGreaterThanOrEqualTo(1L);

    Map<String, Object> overlapReq =
        Map.of(
            "timezone",
            "Africa/Casablanca",
            "slotDurationMinutes",
            30,
            "weeklySlots",
            List.of(
                Map.of("dayOfWeek", "MONDAY", "start", "09:00", "end", "11:00"),
                Map.of("dayOfWeek", "MONDAY", "start", "10:00", "end", "12:00")));
    assertProblem(
        send("PUT", "/api/doctors/me/schedule", overlapReq, doctorToken),
        422,
        "DOC_SCHEDULE_OVERLAP");

    LocalDate monday = LocalDate.now(CASABLANCA).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    Instant from = monday.atStartOfDay(CASABLANCA).toInstant();
    Instant to = from.plus(Duration.ofDays(1));
    Reply slots =
        send("GET", "/api/doctors/" + doctorId + "/slots?from=" + from + "&to=" + to, null, null);
    assertThat(slots.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/available-slots.schema.json", slots.body());
    assertThat(slots.json().get("slots")).hasSize(4);

    Instant absFrom =
        ZonedDateTime.of(monday, java.time.LocalTime.of(9, 0), CASABLANCA).toInstant();
    Instant absTo = ZonedDateTime.of(monday, java.time.LocalTime.of(10, 0), CASABLANCA).toInstant();
    Reply absence =
        send(
            "POST",
            "/api/doctors/me/absences",
            Map.of("from", absFrom.toString(), "to", absTo.toString(), "reason", "Formation"),
            doctorToken);
    assertThat(absence.status()).isEqualTo(201);
    contracts.assertValid("http/doctor/absence.schema.json", absence.body());

    Reply afterAbsence =
        send("GET", "/api/doctors/" + doctorId + "/slots?from=" + from + "&to=" + to, null, null);
    assertThat(afterAbsence.json().get("slots")).hasSize(2);

    String absenceId = absence.json().get("id").asString();
    assertThat(send("DELETE", "/api/doctors/me/absences/" + absenceId, null, doctorToken).status())
        .isEqualTo(204);
    Reply afterDelete =
        send("GET", "/api/doctors/" + doctorId + "/slots?from=" + from + "&to=" + to, null, null);
    assertThat(afterDelete.json().get("slots")).hasSize(4);

    Instant maxTo = from.plus(Duration.ofDays(14));
    Reply exactLimit =
        send(
            "GET", "/api/doctors/" + doctorId + "/slots?from=" + from + "&to=" + maxTo, null, null);
    assertThat(exactLimit.status()).isEqualTo(200);
    contracts.assertValid("http/doctor/available-slots.schema.json", exactLimit.body());

    Instant overLimit = maxTo.plus(Duration.ofMinutes(1));
    assertProblem(
        send(
            "GET",
            "/api/doctors/" + doctorId + "/slots?from=" + from + "&to=" + overLimit,
            null,
            null),
        400,
        "DOC_SLOTS_RANGE_TOO_LONG");
  }

  private UUID registerDoctor(String displayName) throws Exception {
    UUID id = UUID.randomUUID();
    UUID eventId = UUID.randomUUID();
    publishUserEvent(eventId, id, displayName, "DOCTOR");
    awaitProcessed(eventId);
    return id;
  }

  private void registerAndVerify(
      UUID id, String displayName, String licenseNumber, String specialtyCode) throws Exception {
    UUID eventId = UUID.randomUUID();
    publishUserEvent(eventId, id, displayName, "DOCTOR");
    awaitProcessed(eventId);
    updateProfile(id, displayName, licenseNumber, List.of(specialtyCode));
    Reply verified =
        send(
            "PATCH",
            "/api/admin/doctors/" + id + "/verification",
            Map.of("status", "VERIFIED"),
            token(ADMIN_ID, "ADMIN", true));
    assertThat(verified.status()).isEqualTo(200);
  }

  private Reply updateProfile(
      UUID doctorId, String displayName, String licenseNumber, List<String> specialties)
      throws Exception {
    return send(
        "PUT",
        "/api/doctors/me",
        profileBody(displayName, licenseNumber, specialties),
        token(doctorId, "DOCTOR", false));
  }

  private static Map<String, Object> profileBody(
      String displayName, String licenseNumber, List<String> specialties) {
    return Map.of(
        "displayName",
        displayName,
        "bio",
        "Medecin de test.",
        "licenseNumber",
        licenseNumber,
        "specialtyCodes",
        specialties,
        "consultationMode",
        "VIDEO");
  }

  private void publishUserEvent(UUID eventId, UUID userId, String displayName, String role) {
    Map<String, Object> envelope =
        Map.of(
            "eventId",
            eventId.toString(),
            "eventType",
            "USER_REGISTERED",
            "eventVersion",
            1,
            "occurredAt",
            Instant.now().toString(),
            "producer",
            "auth-service",
            "aggregateId",
            userId.toString(),
            "payload",
            Map.of(
                "userId",
                userId.toString(),
                "email",
                "user-" + userId + "@example.ma",
                "displayName",
                displayName,
                "role",
                role,
                "status",
                "ACTIVE"));
    String payload = json.writeValueAsString(envelope);
    contracts.assertValid("events/user-event.schema.json", payload);
    kafka.send("user-events", userId.toString(), payload).join();
  }

  private void awaitProcessed(UUID eventId) throws InterruptedException {
    long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
    while (System.nanoTime() < deadline) {
      boolean exists =
          jdbc.sql("SELECT EXISTS (SELECT 1 FROM processed_events WHERE event_id = ?)")
              .param(eventId)
              .query(Boolean.class)
              .single();
      if (exists) {
        return;
      }
      Thread.sleep(100);
    }
    throw new AssertionError("Evenement non traite dans le delai : " + eventId);
  }

  private void assertProblem(Reply reply, int status, String code) {
    assertThat(reply.status()).isEqualTo(status);
    assertThat(reply.contentType()).contains("application/problem+json");
    contracts.assertValid("http/problem-detail.schema.json", reply.body());
    assertThat(reply.json().get("code").asString()).isEqualTo(code);
  }

  private Reply send(String method, String path, Object body, String bearerToken) throws Exception {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    if (bearerToken != null) {
      request.header("Authorization", "Bearer " + bearerToken);
    }
    HttpResponse<String> response =
        http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    String contentType = response.headers().firstValue("Content-Type").orElse("");
    return new Reply(response.statusCode(), contentType, response.body(), json);
  }

  private static String token(UUID sub, String role, boolean mfa) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(sub.toString())
            .issuer(ISSUER)
            .audience(AUDIENCE)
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
          .keyID("doctor-it-key")
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .generate();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private record Reply(int status, String contentType, String body, JsonMapper mapper) {
    JsonNode json() {
      return mapper.readTree(body);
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
