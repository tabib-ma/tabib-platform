package com.teleconsult.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.notification.infrastructure.messaging.AppointmentEventsListener;
import com.teleconsult.notification.infrastructure.messaging.UserEventsListener;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.nio.file.Files;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** De l'événement à la boîte de réception, avec un vrai serveur SMTP (Mailpit). */
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(
    properties = {
      "spring.cloud.config.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "spring.kafka.listener.auto-startup=false",
      "platform.outbox.poll-delay-ms=3600000"
    })
class NotificationEmailIT {

  private static final String DOCTOR = "22222222-2222-4222-8222-222222222222";
  private static final String PATIENT = "11111111-1111-4111-8111-111111111111";

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  @Container
  static final GenericContainer<?> MAILPIT =
      new GenericContainer<>("axllent/mailpit:v1.34.0")
          .withEnv("MP_ENABLE_CHAOS", "true")
          .withExposedPorts(1025, 8025);

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();

  @Autowired private JdbcClient jdbc;
  @Autowired private UserEventsListener users;
  @Autowired private AppointmentEventsListener appointments;

  @DynamicPropertySource
  static void smtp(DynamicPropertyRegistry registry) {
    registry.add("spring.mail.host", MAILPIT::getHost);
    registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
  }

  @Test
  void envoieUnSeulEmailParDestinataireMemeAuRejeu() throws Exception {
    smtpAnswers(451, 0);
    register(PATIENT, "Youssef Benali", "patient@example.ma");
    register(DOCTOR, "Amina Idrissi", "medecin@example.ma");
    String created = example("appointment-event/appointment-created");
    appointments.onMessage(created);
    appointments.onMessage(created);

    JsonNode inbox = mailpit().get().uri("/messages").retrieve().body(JsonNode.class);
    assertThat(inbox.path("messages"))
        .extracting(m -> m.at("/To/0/Address").asString() + " " + m.path("Subject").asString())
        .containsExactlyInAnyOrder(
            "patient@example.ma Bienvenue sur Tabib",
            "medecin@example.ma Bienvenue sur Tabib",
            "patient@example.ma Demande de rendez-vous enregistrée",
            "medecin@example.ma Demande de rendez-vous enregistrée");
    assertThat(
            jdbc.sql("SELECT DISTINCT status FROM notifications WHERE sent_at IS NOT NULL")
                .query(String.class)
                .list())
        .containsExactly("SENT");
  }

  @ParameterizedTest
  @CsvSource({"451,FAILED 3 NOTIF_EMAIL_UNAVAILABLE", "550,FAILED 1 NOTIF_EMAIL_REJECTED"})
  void traceUnRefusSansJournaliserLAdresse(int smtpCode, String outcome, CapturedOutput logs)
      throws Exception {
    smtpAnswers(smtpCode, 100);
    String user = UUID.randomUUID().toString();
    register(user, "Nom Confidentiel", "adresse.confidentielle@example.ma");

    assertThat(
            jdbc.sql(
                    "SELECT status || ' ' || attempts || ' ' || last_error FROM notifications"
                        + " WHERE recipient_id = CAST(:user AS uuid)")
                .param("user", user)
                .query(String.class)
                .single())
        .isEqualTo(outcome);
    assertThat(logs.getAll())
        .contains(outcome.substring(outcome.lastIndexOf(' ') + 1))
        .doesNotContainIgnoringCase("confidentiel");
  }

  private void smtpAnswers(int code, int probability) {
    mailpit()
        .put()
        .uri("/chaos")
        .contentType(MediaType.APPLICATION_JSON)
        .body("{\"Recipient\":{\"ErrorCode\":%d,\"Probability\":%d}}".formatted(code, probability))
        .retrieve()
        .toBodilessEntity();
  }

  private static RestClient mailpit() {
    return RestClient.create(
        "http://%s:%d/api/v1".formatted(MAILPIT.getHost(), MAILPIT.getMappedPort(8025)));
  }

  private void register(String userId, String name, String email) throws Exception {
    users.onMessage(
        example("user-event/user-registered")
            .replace("aaaaaaaa-0000-4000-8000-000000000030", UUID.randomUUID().toString())
            .replace("55555555-5555-4555-8555-555555555555", userId)
            .replace("Amina Idrissi", name)
            .replace("amina.idrissi@example.ma", email));
  }

  private String example(String name) throws Exception {
    return Files.readString(
        contracts.contractsDirectory().resolve("examples/valid/" + name + ".json"));
  }
}
