package com.teleconsult.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** De Kafka à la base, avec les exemples de contracts/examples/valid/. */
@Testcontainers
@SpringBootTest(
    properties = {
      "spring.cloud.config.enabled=false",
      "eureka.client.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "spring.kafka.consumer.properties.metadata.max.age.ms=1000",
      "platform.outbox.poll-delay-ms=3600000"
    })
class NotificationFlowIT {

  private static final String DOCTOR = "22222222-2222-4222-8222-222222222222";
  private static final String PATIENT = "11111111-1111-4111-8111-111111111111";

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  @Container @ServiceConnection
  static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.0");

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();

  @Autowired private JdbcClient jdbc;
  @Autowired private KafkaTemplate<String, String> kafka;

  @Test
  void notifieLesParticipantsUneSeuleFois() throws Exception {
    register(PATIENT, "Youssef Benali", "patient@example.ma");
    register(DOCTOR, "Amina Idrissi", "medecin@example.ma");
    String created = example("appointment-event/appointment-created");
    publish("appointment-events", created);
    publish("appointment-events", created);
    publish("appointment-events", example("appointment-event/consultation-started"));
    publish("appointment-events", example("appointment-event/appointment-confirmed"));

    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() ->
            assertThat(notifications())
                .containsExactlyInAnyOrder(
                    PATIENT + " welcome",
                    DOCTOR + " welcome",
                    PATIENT + " appointment-requested",
                    DOCTOR + " appointment-requested",
                    PATIENT + " appointment-confirmed"));
  }

  private List<String> notifications() {
    return jdbc.sql("SELECT recipient_id || ' ' || template FROM notifications")
        .query(String.class)
        .list();
  }

  private void register(String userId, String name, String email) throws Exception {
    String event =
        example("user-event/user-registered")
            .replace("aaaaaaaa-0000-4000-8000-000000000030", UUID.randomUUID().toString())
            .replace("55555555-5555-4555-8555-555555555555", userId)
            .replace("Amina Idrissi", name)
            .replace("amina.idrissi@example.ma", email);
    contracts.assertValid("events/user-event.schema.json", event);
    publish("user-events", event);
    await()
        .atMost(Duration.ofSeconds(30))
        .until(() -> notifications().contains(userId + " welcome"));
  }

  private void publish(String topic, String event) {
    kafka.send(topic, "cle", event).join();
  }

  private String example(String name) throws Exception {
    return Files.readString(
        contracts.contractsDirectory().resolve("examples/valid/" + name + ".json"));
  }
}
