package com.teleconsult.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpHandlers;
import com.sun.net.httpserver.HttpServer;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Pannes de l'audit et de doctor-service : ce que le service rattrape, isole, évite ou refuse. */
@Testcontainers
@AutoConfigureRestTestClient
@ExtendWith(OutputCaptureExtension.class)
@Import(AppointmentFlowIT.FakeTokens.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.open-in-view=false", // comme config-repo/application.yml
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.appointment.scan-initial-delay-ms=3600000",
      "tabib.appointment.read-audit-retry-ms=100"
    })
class AppointmentOutageIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  /** Créneau libre, en 2100 : la réservation le compare à l'heure réelle, pas à celle du test. */
  private static final Instant FREE = Instant.parse("2100-01-15T09:30:00Z");

  private static final String REASON = "motif-fictif-de-test";
  private static final int SILENCE = 0;
  private static HttpServer doctorService;
  private static volatile HttpHandler doctorAnswer;

  /** Heure du service : elle n'avance que si un test le demande. */
  private static volatile Instant now = Instant.parse("2027-01-10T08:00:00Z");

  /** Un élément par appel à doctor-service : les connexions à la base tenues à ce moment-là. */
  private final List<Integer> calls = new CopyOnWriteArrayList<>();

  /** Statut HTTP que doctor-service rend au n-ième appel, ou SILENCE. */
  private volatile IntUnaryOperator status = call -> 200;

  private final UUID patient = UUID.randomUUID();
  @TestBean private Clock clock;
  @Autowired private RestTestClient client;
  @Autowired private JdbcClient jdbc;
  @Autowired private HikariDataSource pool;
  @Autowired private AppointmentRepository appointments;

  static Clock clock() {
    return ((InstantSource) () -> now).withZone(ZoneOffset.UTC);
  }

  @DynamicPropertySource
  static void startDoctorService(DynamicPropertyRegistry registry) throws IOException {
    InetAddress host = InetAddress.getLoopbackAddress();
    InetSocketAddress anyPort = new InetSocketAddress(host, 0);
    doctorService = HttpServer.create(anyPort, 0, "/", call -> doctorAnswer.handle(call));
    doctorService.start();
    String url = "http://" + host.getHostAddress() + ":" + doctorService.getAddress().getPort();
    registry.add("tabib.doctor-service.base-url", () -> url);
  }

  @AfterAll
  static void stopDoctorService() {
    doctorService.stop(0);
  }

  @BeforeEach
  void prepare() {
    now = now.plus(Duration.ofHours(1)); // la pause laissée par un autre test est finie
    doctorAnswer = this::answer;
    client = client.mutate().defaultHeader("Authorization", "Bearer PATIENT." + patient).build();
  }

  @Test
  void uneTraceRefuseeEstEcriteUneFoisASaDateEtLesLogsNeDisentRienDuPatient(CapturedOutput logs) {
    UUID id = appointment();
    // La base refuse l'audit tant que cette séquence, qui compte les essais, est sous 1000.
    jdbc.sql("CREATE SEQUENCE attempts").update();
    String refusal = "ADD CONSTRAINT audit_down CHECK (nextval('attempts') > 1000) NOT VALID";
    jdbc.sql("ALTER TABLE appointment_read_audit " + refusal).update();
    String list = "LIST " + now.getEpochSecond();
    readDuringAuditOutage("/me", list);
    String detail = "DETAIL " + id + " " + now.getEpochSecond();
    readDuringAuditOutage("/" + id, detail); // ce rattrapage ne réécrit pas la première trace

    assertThat(traces()).containsExactly(list, detail);
    assertThat(logs.getAll()).contains("audit_down");
    assertThat(logs.getAll()).doesNotContain(patient.toString(), id.toString(), REASON);
  }

  @Test
  void deuxMedecinsEnErreurNeMasquentPasLeNomDesTroisAutres() {
    IntStream.range(0, 5).forEach(any -> appointment());
    status = call -> call == 2 || call == 4 ? 500 : 200;

    assertThat(names()).containsExactlyInAnyOrder("Dr 1", null, "Dr 3", null, "Dr 5");
  }

  @Test
  void siTousLesMedecinsSontEnErreurLaRechercheSArreteApresDeuxAppels() {
    IntStream.range(0, 5).forEach(any -> appointment());
    status = call -> 500;

    assertThat(names()).hasSize(5).containsOnlyNulls();
    assertThat(calls).hasSize(2);
  }

  @Test
  void apresUnSilenceAucunNomNEstDemandePendantDixSecondes() {
    appointment();
    status = call -> SILENCE;
    assertThat(names()).containsOnlyNulls();

    status = call -> 200;
    now = now.plusSeconds(9);
    assertThat(names()).containsOnlyNulls();
    assertThat(calls).as("appels, celui du silence compris").hasSize(1);
    Map<String, ?> body = Map.of("doctorId", UUID.randomUUID(), "startAt", FREE, "reason", REASON);
    RestTestClient.RequestHeadersSpec<?> post = client.post().uri("/api/appointments").body(body);
    post.header("Idempotency-Key", patient.toString()).exchange().expectStatus().isCreated();

    now = now.plusSeconds(2);
    assertThat(names()).hasSize(2).doesNotContainNull();
  }

  @Test
  void laLectureNeTientAucuneConnexionPendantLAttenteDeDoctorService() {
    UUID id = appointment();
    read("/me");
    read("/" + id);

    assertThat(calls).as("connexions tenues par la liste, puis le détail").containsExactly(0, 0);
  }

  @Test
  void sansAdresseDeDoctorServiceLeServiceNeDemarrePasEtNommeLaVariable() {
    SpringApplicationBuilder service = new SpringApplicationBuilder(AppointmentApplication.class);
    service.sources(AppointmentFlowIT.FakeTokens.class).environment(new MockEnvironment());
    String[] settings = { // les variables du poste sont ignorées : tout est ici, sauf l'adresse
      "--server.port=0",
      "--spring.cloud.config.enabled=false",
      "--eureka.client.enabled=false",
      "--platform.outbox.poll-delay-ms=3600000",
      "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
      "--spring.datasource.username=" + POSTGRES.getUsername(),
      "--spring.datasource.password=" + POSTGRES.getPassword()
    };

    assertThatThrownBy(() -> service.run(settings).close())
        .hasMessageContaining("TABIB_DOCTORSERVICE_BASEURL");
  }

  /** Faux doctor-service (contracts/http/doctor) : nom et créneau libre, ou la panne choisie. */
  private void answer(HttpExchange exchange) throws IOException {
    calls.add(pool.getHikariPoolMXBean().getActiveConnections());
    int code = status.applyAsInt(calls.size());
    if (code == SILENCE) {
      return; // connexion ouverte, aucune réponse : l'appelant attend son délai maximal
    }
    String body =
        "{\"displayName\":\"Dr %d\",\"slots\":[{\"startAt\":\"%s\",\"endAt\":\"%s\"}]}"
            .formatted(calls.size(), FREE, FREE.plus(Duration.ofMinutes(30)));
    HttpHandlers.of(code, Headers.of("Content-Type", "application/json"), body).handle(exchange);
  }

  /** Lit pendant que la base refuse l'audit, nouvel essai compris, puis attend la trace. */
  private void readDuringAuditOutage(String path, String trace) {
    jdbc.sql("ALTER SEQUENCE attempts RESTART 1").update();
    read(path);
    String retried = "SELECT last_value > 1 FROM attempts";
    await("nouvel essai").until(() -> jdbc.sql(retried).query(Boolean.class).single());
    now = now.plus(Duration.ofHours(1));
    jdbc.sql("ALTER SEQUENCE attempts RESTART 1001").update();
    await("trace rattrapée").untilAsserted(() -> assertThat(traces()).contains(trace));
  }

  /** Traces d'audit du patient : action, rendez-vous et date de lecture en secondes. */
  private List<String> traces() {
    String trace = "concat_ws(' ', action, appointment_id, extract(epoch FROM read_at)::bigint)";
    String reads = " FROM appointment_read_audit WHERE actor_id = ? ORDER BY read_at";
    return jdbc.sql("SELECT " + trace + reads).param(patient).query(String.class).list();
  }

  /** Rendez-vous du patient avec un nouveau médecin. */
  private UUID appointment() {
    UUID id = UUID.randomUUID();
    TimeSlot slot = TimeSlot.of(now.plus(Duration.ofDays(1)), Duration.ofMinutes(30));
    appointments.save(Appointment.book(id, patient, UUID.randomUUID(), slot, REASON, now));
    return id;
  }

  private RestTestClient.ResponseSpec read(String path) {
    return client.get().uri("/api/appointments" + path).exchange().expectStatus().isOk();
  }

  /** Nom du médecin sur chaque ligne de la liste ; null s'il manque. */
  private List<String> names() {
    String page = read("/me").expectBody(String.class).returnResult().getResponseBody();
    return JsonPath.read(page, "$.content[*].doctorName");
  }
}
