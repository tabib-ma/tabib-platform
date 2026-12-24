package com.teleconsult.appointment;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** La lecture des rendez-vous survit à une panne de l'audit ou de doctor-service. */
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(AppointmentFlowIT.FakeTokens.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "platform.outbox.poll-delay-ms=3600000"
    })
class AppointmentReadResilienceIT {

  private static final String REASON = "motif-fictif-de-test";
  private static final String LIST = "/api/appointments/me";
  private static final String PAGE_SCHEMA = "http/appointment/appointment-page.schema.json";
  private static final String DETAIL_SCHEMA = "http/appointment/appointment-detail.schema.json";
  private static final String AUDIT = "ALTER TABLE appointment_read_audit ";
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  /** Médecins demandés à doctor-service pendant la dernière lecture. */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  private static HttpServer doctorService;
  private static volatile boolean silent;
  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();
  private final UUID patient = UUID.randomUUID();
  private final Instant start = Instant.parse("2027-01-15T09:30:00Z");

  @Value("${local.server.port}")
  private int port;

  @Autowired private JsonMapper json;
  @Autowired private JdbcClient jdbc;
  @Autowired private AppointmentRepository appointments;

  /** Faux doctor-service : rend un nom, 404 pour un médecin inconnu, ou ne répond jamais. */
  @DynamicPropertySource
  static void startDoctorService(DynamicPropertyRegistry registry) throws IOException {
    doctorService =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    doctorService.createContext("/api/doctors/", AppointmentReadResilienceIT::answer);
    doctorService.start();
    int doctorPort = doctorService.getAddress().getPort();
    registry.add("tabib.doctor-service.base-url", () -> url(doctorPort));
  }

  @AfterAll
  static void stopDoctorService() {
    doctorService.stop(0);
  }

  @Test
  void laListeSAfficheMemeSiLAuditEchoue() throws Exception {
    UUID doctor = UUID.randomUUID();
    UUID id = appointment(doctor, 0);

    List<JsonNode> rows = rows(withBrokenAudit(LIST));

    assertThat(rows).extracting(row -> row.get("id").asString()).containsExactly(id.toString());
    assertThat(names(rows)).containsExactly("Dr " + doctor);
  }

  @Test
  void leDetailSAfficheMemeSiLAuditEchoue() throws Exception {
    UUID id = appointment(UUID.randomUUID(), 0);

    HttpResponse<String> detail = withBrokenAudit("/api/appointments/" + id);

    assertThat(detail.statusCode()).as(detail.body()).isEqualTo(200);
    contracts.assertValid(DETAIL_SCHEMA, detail.body());
    assertThat(json.readTree(detail.body()).get("reason").asString()).isEqualTo(REASON);
  }

  /** En dernier : une panne mémorisée par le service ne doit pas gêner les autres tests. */
  @Test
  @Order(Integer.MAX_VALUE)
  void unDoctorServiceMuetNeCouteQuUnAppelEtLaListeSAfficheSansNoms() throws Exception {
    IntStream.range(0, 10).forEach(rank -> appointment(UUID.randomUUID(), rank));
    silent = true;

    List<JsonNode> rows = rows(get(LIST));

    assertThat(rows).hasSize(10);
    assertThat(names(rows)).isEmpty();
    assertThat(CALLS).as("appels à doctor-service en panne").hasSize(1);
  }

  @Test
  void unMedecinInconnuNEmpechePasDAfficherLeNomDesAutres() throws Exception {
    // L'inconnu est au milieu : quel que soit le tri, un médecin connu est demandé après lui.
    UUID first = UUID.randomUUID();
    UUID last = UUID.randomUUID();
    appointment(first, 0);
    appointment(unknownDoctor(), 1);
    appointment(last, 2);

    List<JsonNode> rows = rows(get(LIST));

    assertThat(rows).hasSize(3);
    assertThat(names(rows)).containsExactlyInAnyOrder("Dr " + first, "Dr " + last);
  }

  @Test
  void unMemeMedecinNEstDemandeQuUneFoisParListe() throws Exception {
    UUID known = UUID.randomUUID();
    UUID unknown = unknownDoctor();
    IntStream.range(0, 3).forEach(rank -> appointment(known, rank));
    IntStream.range(3, 6).forEach(rank -> appointment(unknown, rank));

    List<JsonNode> rows = rows(get(LIST));

    assertThat(names(rows)).hasSize(3).containsOnly("Dr " + known);
    assertThat(CALLS).containsExactlyInAnyOrder(known.toString(), unknown.toString());
  }

  @Test
  void leLogDUnEchecDAuditNeContientAucuneDonneeDeSante(CapturedOutput output) throws Exception {
    UUID id = appointment(UUID.randomUUID(), 0);
    Logger application = (Logger) LoggerFactory.getLogger("com.teleconsult");
    ListAppender<ILoggingEvent> events = new ListAppender<>();
    events.start();
    application.addAppender(events);
    withBrokenAudit(LIST);
    withBrokenAudit("/api/appointments/" + id);
    application.detachAppender(events);

    assertThat(events.list).anyMatch(event -> event.getLevel().isGreaterOrEqual(Level.WARN));
    assertThat(output.getAll()).doesNotContain(REASON);
  }

  private static void answer(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();
    String id = path.substring(path.lastIndexOf('/') + 1);
    CALLS.add(id);
    if (silent) {
      return; // connexion ouverte, aucune réponse : l'appelant attend son délai maximal
    }
    byte[] body = "{\"displayName\":\"Dr %s\"}".formatted(id).getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(id.startsWith("00000000-") ? 404 : 200, body.length);
    exchange.getResponseBody().write(body);
    exchange.close();
  }

  private static UUID unknownDoctor() {
    return new UUID(0, UUID.randomUUID().getLeastSignificantBits());
  }

  private UUID appointment(UUID doctorId, int rank) {
    TimeSlot slot = TimeSlot.of(start.plus(Duration.ofHours(rank)), Duration.ofMinutes(30));
    UUID id = UUID.randomUUID();
    appointments.save(
        Appointment.book(id, patient, doctorId, slot, REASON, start.minus(Duration.ofDays(5))));
    return id;
  }

  /** PostgreSQL refuse toute nouvelle ligne d'audit pendant la lecture. */
  private HttpResponse<String> withBrokenAudit(String path) throws Exception {
    jdbc.sql(AUDIT + "ADD CONSTRAINT panne_audit CHECK (false) NOT VALID").update();
    try {
      return get(path);
    } finally {
      jdbc.sql(AUDIT + "DROP CONSTRAINT panne_audit").update();
    }
  }

  private HttpResponse<String> get(String path) throws IOException, InterruptedException {
    CALLS.clear();
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(url(port) + path))
            .header("Authorization", "Bearer PATIENT." + patient)
            .build();
    return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private static String url(int port) {
    return "http://" + InetAddress.getLoopbackAddress().getHostAddress() + ":" + port;
  }

  /** Lignes d'une liste rendue avec succès et conforme au contrat. */
  private List<JsonNode> rows(HttpResponse<String> list) {
    assertThat(list.statusCode()).as(list.body()).isEqualTo(200);
    contracts.assertValid(PAGE_SCHEMA, list.body());
    return json.readTree(list.body()).get("content").valueStream().toList();
  }

  private static List<String> names(List<JsonNode> rows) {
    return rows.stream()
        .filter(row -> row.hasNonNull("doctorName"))
        .map(row -> row.get("doctorName").asString())
        .toList();
  }
}
