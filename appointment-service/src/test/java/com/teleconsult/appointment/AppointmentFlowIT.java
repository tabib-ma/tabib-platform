package com.teleconsult.appointment;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Réservation, décisions et téléconsultation sur un vrai PostgreSQL (AP-R1, AP-03, AP-R2, AP-06).
 */
@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.application.name=appointment-service",
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.security.mfa-required=false"
    })
class AppointmentFlowIT {

  private static final String REASON = "Douleur au genou";
  private static final String DETAIL = "http/appointment/appointment-detail.schema.json";
  private static final Duration SLOT = Duration.ofMinutes(30);

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  private static HttpServer doctorService;
  private static volatile int doctorStatus = 200;

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();
  private final HttpClient http = HttpClient.newHttpClient();
  private final UUID doctor = UUID.randomUUID();
  private final String asDoctor = "DOCTOR:" + doctor;
  private final String asPatient = "PATIENT:" + UUID.randomUUID();
  private final Instant start =
      Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.HOURS);

  @Value("${local.server.port}")
  private int port;

  @Autowired private JsonMapper json;
  @Autowired private JdbcClient jdbc;

  /** Faux doctor-service : comme le vrai, ne rend que les créneaux entiers entre from et to. */
  @BeforeAll
  static void startDoctorService() throws IOException {
    doctorService = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    doctorService.createContext(
        "/api/doctors/",
        exchange -> {
          String[] query = exchange.getRequestURI().getQuery().split("[=&]");
          Instant from = Instant.parse(query[1]);
          Instant to = Instant.parse(query[3]);
          List<String> slots = new ArrayList<>();
          for (Instant at = from; !at.plus(SLOT).isAfter(to); at = at.plus(SLOT)) {
            slots.add("{\"startAt\":\"%s\",\"endAt\":\"%s\"}".formatted(at, at.plus(SLOT)));
          }
          byte[] body =
              ("{\"slots\":[" + String.join(",", slots) + "]}").getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(doctorStatus, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    doctorService.start();
  }

  @AfterAll
  static void stopDoctorService() {
    doctorService.stop(0);
  }

  @DynamicPropertySource
  static void doctorServiceUrl(DynamicPropertyRegistry registry) {
    registry.add(
        "tabib.doctor-service.base-url",
        () -> "http://localhost:" + doctorService.getAddress().getPort());
  }

  @Test
  void reserveChiffreLeMotifEtPublieLEvenementSansLui() throws Exception {
    Reply booked = book(asPatient, start);

    assertThat(booked.status()).isEqualTo(201);
    contracts.assertValid(DETAIL, booked.body());
    assertThat(booked.text("status")).isEqualTo("PENDING");
    assertThat(booked.text("reason")).isEqualTo(REASON);
    assertThat(booked.text("endAt")).isEqualTo(start.plus(SLOT).toString());
    String stored =
        jdbc.sql("SELECT reason FROM appointments WHERE id = ?::uuid")
            .param(booked.text("id"))
            .query(String.class)
            .single();
    assertThat(stored).isNotBlank().doesNotContain("genou");
    List<String> events = events(booked.text("id"));
    assertThat(events).hasSize(1);
    contracts.assertValid("events/appointment-event.schema.json", events.getFirst());
    assertThat(events.getFirst()).contains("APPOINTMENT_CREATED").doesNotContain("genou");
  }

  @Test
  void rendLaMemeReponseAuRejeuDeLaMemeCle() throws Exception {
    String key = UUID.randomUUID().toString();
    Reply first = book(asPatient, start, REASON, key);
    Reply replay = book(asPatient, start, REASON, key);

    assertThat(first.status()).isEqualTo(201);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.body()).isEqualTo(first.body());
    assertThat(bookings()).isEqualTo(1);
    assertThat(events(first.text("id"))).hasSize(1);
  }

  @Test
  void refuseLaMemeCleAvecUnAutreCorps() throws Exception {
    String key = UUID.randomUUID().toString();
    assertThat(book(asPatient, start, REASON, key).status()).isEqualTo(201);

    String reused = "COMMON_IDEMPOTENCY_KEY_REUSED";
    assertProblem(book(asPatient, start.plus(SLOT), REASON, key), 422, reused);
    assertProblem(book(asPatient, start, "Autre motif", key), 422, reused);
    assertProblem(book(asPatient, start, REASON, "pas-un-uuid"), 400, "COMMON_VALIDATION_FAILED");
    assertThat(bookings()).isEqualTo(1);
  }

  @Test
  void unDoubleClicSimultaneRendLeMemeRendezVous() {
    String key = UUID.randomUUID().toString();
    List<CompletableFuture<Reply>> clicks = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      clicks.add(CompletableFuture.supplyAsync(() -> bookQuietly(asPatient, key)));
    }
    List<Reply> replies = clicks.stream().map(CompletableFuture::join).toList();

    assertThat(replies).extracting(Reply::status).containsOnly(201);
    assertThat(replies)
        .extracting(reply -> reply.text("id"))
        .containsOnly(replies.getFirst().text("id"));
    assertThat(bookings()).isEqualTo(1);
  }

  @Test
  void uneCleNeSertQuASonPatientEtResteLibreApresUnEchec() throws Exception {
    String key = UUID.randomUUID().toString();
    doctorStatus = 404;
    try {
      assertProblem(book(asPatient, start, REASON, key), 422, "APPT_DOCTOR_UNAVAILABLE");
    } finally {
      doctorStatus = 200;
    }
    Reply retried = book(asPatient, start, REASON, key);
    Reply other = book("PATIENT:" + UUID.randomUUID(), start.plus(SLOT), REASON, key);

    assertThat(retried.status()).isEqualTo(201);
    assertThat(other.status()).isEqualTo(201);
    assertThat(other.text("id")).isNotEqualTo(retried.text("id"));
  }

  @Test
  void deuxReservationsSimultaneesNEnDonnentQuUne() {
    List<CompletableFuture<Integer>> attempts = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      String patient = "PATIENT:" + UUID.randomUUID();
      attempts.add(CompletableFuture.supplyAsync(() -> bookQuietly(patient)));
    }
    List<Integer> statuses = attempts.stream().map(CompletableFuture::join).toList();

    assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
    long active =
        jdbc.sql("SELECT count(*) FROM appointments WHERE doctor_id = ?")
            .param(doctor)
            .query(Long.class)
            .single();
    assertThat(active).isEqualTo(1);
  }

  @Test
  void refuseUnCreneauDejaPrisHorsHoraireOuPasse() throws Exception {
    assertThat(book(asPatient, start).status()).isEqualTo(201);
    assertProblem(book("PATIENT:" + UUID.randomUUID(), start), 409, "APPT_SLOT_TAKEN");
    Instant past = start.minus(Duration.ofDays(10));
    assertProblem(book(asPatient, past), 422, "APPT_SLOT_IN_PAST");
    doctorStatus = 404;
    try {
      assertProblem(book(asPatient, start.plus(SLOT)), 422, "APPT_DOCTOR_UNAVAILABLE");
      doctorStatus = 500;
      assertProblem(book(asPatient, start.plus(SLOT)), 503, "COMMON_SERVICE_UNAVAILABLE");
    } finally {
      doctorStatus = 200;
    }
  }

  @Test
  void medecinConfirmePuisLePatientAnnuleEtLeCreneauSeLibere() throws Exception {
    String id = book(asPatient, start).text("id");
    String slots =
        "/api/doctors/" + doctor + "/booked-slots?from=" + start + "&to=" + start.plus(SLOT);

    Reply confirmed = send("PATCH", "/api/appointments/" + id + "/confirm", asDoctor, null);
    contracts.assertValid(DETAIL, confirmed.body());
    assertThat(confirmed.text("status")).isEqualTo("CONFIRMED");
    Reply taken = send("GET", slots, null, null);
    contracts.assertValid("http/appointment/booked-slots.schema.json", taken.body());
    assertThat(taken.json().get("slots")).hasSize(1);

    Reply cancelled = send("PATCH", "/api/appointments/" + id + "/cancel", asPatient, Map.of());
    assertThat(cancelled.text("status")).isEqualTo("CANCELLED");
    assertThat(events(id)).hasSize(3);
    assertThat(book("PATIENT:" + UUID.randomUUID(), start).status()).isEqualTo(201);
  }

  @Test
  void filtreMesRendezVousParStatut() throws Exception {
    String first = book(asPatient, start).text("id");
    book(asPatient, start.plus(SLOT));
    send("PATCH", "/api/appointments/" + first + "/confirm", asDoctor, null);

    Reply pending = send("GET", "/api/appointments/me?status=PENDING", asDoctor, null);
    contracts.assertValid("http/appointment/appointment-page.schema.json", pending.body());
    assertThat(pending.json().get("totalElements").asInt()).isEqualTo(1);
    Reply all = send("GET", "/api/appointments/me", asPatient, null);
    assertThat(all.json().get("totalElements").asInt()).isEqualTo(2);
    assertThat(all.body()).doesNotContain("genou");
  }

  @Test
  void ouvreLaSalleSeulementPendantLaConsultation() throws Exception {
    Instant soon = Instant.now().plus(Duration.ofMinutes(5)).truncatedTo(ChronoUnit.SECONDS);
    String path = "/api/appointments/" + book(asPatient, soon).text("id");
    send("PATCH", path + "/confirm", asDoctor, null);
    assertProblem(
        send("GET", path + "/consultation/join", asPatient, null),
        409,
        "APPT_OUTSIDE_CONSULTATION_WINDOW");

    Reply started = send("POST", path + "/consultation/start", asDoctor, null);
    contracts.assertValid("http/appointment/consultation-join.schema.json", started.body());
    Reply joined = send("GET", path + "/consultation/join", asPatient, null);
    assertThat(joined.text("roomUrl")).isEqualTo(started.text("roomUrl"));
    Reply ended = send("POST", path + "/consultation/end", asDoctor, null);
    assertThat(ended.text("status")).isEqualTo("COMPLETED");
    assertThat(send("GET", path + "/consultation/join", asPatient, null).status()).isEqualTo(409);
  }

  @Test
  void protegeChaqueActionSelonLeRole() throws Exception {
    String path = "/api/appointments/" + book(asPatient, start).text("id");
    assertProblem(send("GET", path, null, null), 401, "COMMON_UNAUTHORIZED");
    assertProblem(book(asDoctor, start.plus(SLOT)), 403, "COMMON_FORBIDDEN");
    assertProblem(send("PATCH", path + "/confirm", asPatient, null), 403, "COMMON_FORBIDDEN");
    String otherDoctor = "DOCTOR:" + UUID.randomUUID();
    assertProblem(send("PATCH", path + "/confirm", otherDoctor, null), 403, "APPT_FORBIDDEN");
    assertProblem(send("GET", path, "PATIENT:" + UUID.randomUUID(), null), 403, "APPT_FORBIDDEN");
    String stats = "/api/admin/appointments/stats?from=2027-01-01&to=2027-01-31";
    assertProblem(send("GET", stats, asPatient, null), 403, "COMMON_FORBIDDEN");
    Reply admin = send("GET", stats, "ADMIN:" + UUID.randomUUID(), null);
    contracts.assertValid("http/appointment/appointment-stats.schema.json", admin.body());
  }

  private List<String> events(String appointmentId) {
    return jdbc.sql("SELECT payload FROM outbox WHERE message_key = ? ORDER BY seq")
        .param(appointmentId)
        .query(String.class)
        .list();
  }

  private void assertProblem(Reply reply, int status, String code) {
    assertThat(reply.status()).as(reply.body()).isEqualTo(status);
    contracts.assertValid("http/problem-detail.schema.json", reply.body());
    assertThat(reply.text("code")).isEqualTo(code);
  }

  private int bookQuietly(String patient) {
    return bookQuietly(patient, UUID.randomUUID().toString()).status();
  }

  private Reply bookQuietly(String patient, String key) {
    try {
      return book(patient, start, REASON, key);
    } catch (IOException | InterruptedException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private Reply book(String as, Instant startAt) throws IOException, InterruptedException {
    return book(as, startAt, REASON, UUID.randomUUID().toString());
  }

  private Reply book(String as, Instant startAt, String reason, String key)
      throws IOException, InterruptedException {
    Map<String, String> body =
        Map.of("doctorId", doctor.toString(), "startAt", startAt.toString(), "reason", reason);
    return send("POST", "/api/appointments", as, body, key);
  }

  private long bookings() {
    return jdbc.sql("SELECT count(*) FROM appointments WHERE doctor_id = ?")
        .param(doctor)
        .query(Long.class)
        .single();
  }

  private Reply send(String method, String path, String as, Object body)
      throws IOException, InterruptedException {
    return send(method, path, as, body, UUID.randomUUID().toString());
  }

  private Reply send(String method, String path, String as, Object body, String idempotencyKey)
      throws IOException, InterruptedException {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .header("Idempotency-Key", idempotencyKey)
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    if (as != null) {
      request.header("Authorization", "Bearer " + as.replace(':', '.'));
    }
    HttpResponse<String> response =
        http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    return new Reply(response.statusCode(), response.body(), json);
  }

  private record Reply(int status, String body, JsonMapper mapper) {
    JsonNode json() {
      return mapper.readTree(body);
    }

    String text(String field) {
      return json().get(field).asString();
    }
  }

  /** Jeton de test « ROLE.uuid » : la signature est déjà testée dans platform-starter. */
  @TestConfiguration
  static class FakeTokens {

    @Bean
    JwtDecoder jwtDecoder() {
      return token -> {
        String[] parts = token.split("\\.");
        return Jwt.withTokenValue(token)
            .header("alg", "none")
            .subject(parts[1])
            .claim("roles", List.of(parts[0]))
            .claim("mfa", false)
            .build();
      };
    }
  }
}
