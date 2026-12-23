package com.teleconsult.platform.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.platform.consumer.DeadLetterRouter;
import com.teleconsult.platform.consumer.IdempotentEventHandler;
import com.teleconsult.platform.consumer.ProcessedEventRepository;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import com.teleconsult.platform.correlation.CorrelationIdFilter;
import com.teleconsult.platform.events.EventEnvelope;
import com.teleconsult.platform.events.EventEnvelopeFactory;
import com.teleconsult.platform.outbox.EventMapper;
import com.teleconsult.platform.outbox.KafkaOutboxRelay;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import com.teleconsult.platform.outbox.OutboxRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

/** Outbox, relais, idempotence et DLQ sur de vrais PostgreSQL et Kafka (ST-R2). */
@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "spring.application.name=appointment-service",
      "spring.kafka.consumer.auto-offset-reset=earliest",
      "spring.kafka.consumer.properties.metadata.max.age.ms=1000",
      "platform.outbox.poll-delay-ms=3600000",
      "platform.consumer.retry-delay-ms=100"
    })
class MessagingIT {

  private static final String LISTENED = "listened-events";
  private static final String NO_DLQ = "doctor-schedules";

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  @Container @ServiceConnection
  static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.0");

  private static final Queue<String> ATTEMPTS = new ConcurrentLinkedQueue<>();

  @Autowired private OutboxEventPublisher publisher;
  @Autowired private OutboxRepository outbox;
  @Autowired private KafkaOutboxRelay relay;
  @Autowired private ProcessedEventRepository processed;
  @Autowired private EventEnvelopeFactory envelopes;
  @Autowired private TransactionTemplate tx;
  @Autowired private JdbcClient jdbc;
  @Autowired private KafkaTemplate<String, String> kafka;

  @BeforeEach
  void vide() {
    jdbc.sql("DELETE FROM outbox").update();
    jdbc.sql("CREATE TABLE IF NOT EXISTS effects (label text)").update();
    jdbc.sql("DELETE FROM effects").update();
    ATTEMPTS.clear();
  }

  @Test
  void publieDansLOrdreAvecLaCleEtUneEnveloppeConforme() {
    String topic = "ordre-events";
    MDC.put(CorrelationIdFilter.MDC_KEY, "corr-1");
    try {
      tx.executeWithoutResult(s -> {
        publisher.publish(mapper(topic), "un");
        publisher.publish(mapper(topic), "deux");
        assertThat(outbox.findPending(10)).hasSize(2);
      });
    } finally {
      MDC.remove(CorrelationIdFilter.MDC_KEY);
    }
    relay.relay();
    relay.relay();

    List<ConsumerRecord<String, String>> sent = read(topic);
    assertThat(sent).extracting(ConsumerRecord::key).containsExactly("agg-1", "agg-1");
    assertThat(sent.get(0).value()).contains("\"label\":\"un\"", "\"correlationId\":\"corr-1\"");
    assertThat(sent.get(1).value()).contains("\"label\":\"deux\"");
    ContractSchemaValidator contracts = ContractSchemaValidator.create();
    sent.forEach(r -> contracts.assertValid("events/envelope.schema.json", r.value()));
    assertThat(outbox.findPending(10)).isEmpty();
  }

  @Test
  void nEnregistreRienSiLaTransactionEchoueOuManque() {
    assertThatThrownBy(() ->
            tx.executeWithoutResult(s -> {
              publisher.publish(mapper("rollback-events"), "x");
              throw new IllegalStateException("échec métier");
            }))
        .hasMessage("échec métier");
    assertThatThrownBy(() -> publisher.publish(mapper("rollback-events"), "x"))
        .isInstanceOf(IllegalStateException.class);
    assertThat(outbox.findPending(10)).isEmpty();
  }

  @Test
  void reprendApresUnePanneKafkaSansPerteNiDesordre() {
    String topic = "panne-events";
    tx.executeWithoutResult(
        s -> List.of("un", "deux", "trois").forEach(l -> publisher.publish(mapper(topic), l)));
    KafkaTemplate<String, String> broken = brokenAfterFirstSend();
    new KafkaOutboxRelay(outbox, broken, tx, Clock.systemUTC()).relay();

    verify(broken, times(2)).send(anyString(), anyString(), anyString());
    assertThat(outbox.findPending(10)).hasSize(2);
    relay.relay();
    List<ConsumerRecord<String, String>> sent = read(topic);
    assertThat(sent).hasSize(2);
    assertThat(sent.get(0).value()).contains("deux");
    assertThat(sent.get(1).value()).contains("trois");
  }

  @Test
  void ignoreUnDoublonEtAnnuleLEffetAvecLeMarquage() {
    EventEnvelope<String> event = envelopes.wrap("TEST_EVENT", 1, "agg-1", "x");
    IdempotentEventHandler<String> failing = handler(true);
    assertThatThrownBy(() -> tx.executeWithoutResult(s -> failing.handle(event)))
        .hasMessage("panne");
    assertThat(effects()).isZero();

    IdempotentEventHandler<String> handler = handler(false);
    tx.executeWithoutResult(s -> handler.handle(event));
    tx.executeWithoutResult(s -> handler.handle(event));
    assertThat(effects()).isEqualTo(1);
    assertThatThrownBy(() -> handler.handle(event)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void routeLesEchecsDefinitifsEtReessaieLesTemporaires() {
    kafka.send(LISTENED, "k1", "{illisible").join();
    kafka.send(LISTENED, "k2", "\"temporaire\"").join();
    kafka.send(NO_DLQ, "k3", "{illisible").join();
    kafka.send(NO_DLQ, "k4", "\"fin\"").join();

    long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
    while (System.nanoTime() < deadline
        && !(ATTEMPTS.contains("\"fin\"") && count("\"temporaire\"") == 3)) {
      Thread.onSpinWait();
    }
    assertThat(count("\"temporaire\"")).isEqualTo(3);
    assertThat(count("\"fin\"")).isEqualTo(1);
    assertThat(count("{illisible")).isEqualTo(2);
    List<ConsumerRecord<String, String>> dead = read(LISTENED + ".dlq");
    assertThat(dead).hasSize(1);
    assertThat(dead.getFirst().key()).isEqualTo("k1");
    assertThat(dead.getFirst().value()).isEqualTo("{illisible");
    byte[] error = dead.getFirst().headers().lastHeader(DeadLetterRouter.ERROR_HEADER).value();
    assertThat(new String(error, StandardCharsets.UTF_8)).startsWith("tools.jackson");
    assertThat(read(NO_DLQ + ".dlq")).isEmpty();
  }

  private static long count(String value) {
    return ATTEMPTS.stream().filter(value::equals).count();
  }

  private long effects() {
    return jdbc.sql("SELECT count(*) FROM effects").query(Long.class).single();
  }

  private IdempotentEventHandler<String> handler(boolean fails) {
    return new IdempotentEventHandler<>(processed) {
      @Override
      protected void doHandle(EventEnvelope<String> envelope) {
        jdbc.sql("INSERT INTO effects VALUES (?)").param(envelope.payload()).update();
        if (fails) {
          throw new IllegalStateException("panne");
        }
      }
    };
  }

  @SuppressWarnings("unchecked")
  private static KafkaTemplate<String, String> brokenAfterFirstSend() {
    KafkaTemplate<String, String> template = mock(KafkaTemplate.class);
    when(template.send(anyString(), anyString(), anyString()))
        .thenReturn(CompletableFuture.completedFuture(null))
        .thenReturn(CompletableFuture.failedFuture(new KafkaException("broker absent")));
    return template;
  }

  private static EventMapper<String> mapper(String topic) {
    return new EventMapper<>() {
      @Override
      public String topic(String event) {
        return topic;
      }

      @Override
      public String eventType(String event) {
        return "TEST_EVENT";
      }

      @Override
      public String aggregateId(String event) {
        return "agg-1";
      }

      @Override
      public Object payload(String event) {
        return Map.of("label", event);
      }
    };
  }

  /** Lit tout ce que contient la partition 0 d'un topic. */
  private static List<ConsumerRecord<String, String>> read(String topic) {
    Map<String, Object> config =
        Map.of(
            "bootstrap.servers", KAFKA.getBootstrapServers(), "group.id", "t-" + UUID.randomUUID());
    TopicPartition partition = new TopicPartition(topic, 0);
    List<ConsumerRecord<String, String>> found = new ArrayList<>();
    try (var consumer =
        new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
      if (!consumer.listTopics().containsKey(topic)) {
        return found;
      }
      consumer.assign(List.of(partition));
      consumer.seekToBeginning(List.of(partition));
      long end = consumer.endOffsets(List.of(partition)).get(partition);
      while (consumer.position(partition) < end) {
        consumer.poll(Duration.ofMillis(200)).forEach(found::add);
      }
    }
    return found;
  }

  @SpringBootConfiguration
  @EnableAutoConfiguration
  static class TestApp {

    @Bean
    StubListener stubListener(JsonMapper json) {
      return new StubListener(json);
    }
  }

  static class StubListener {

    private final JsonMapper json;

    StubListener(JsonMapper json) {
      this.json = json;
    }

    @KafkaListener(
        topics = {LISTENED, NO_DLQ},
        groupId = "stub")
    void on(String value) {
      ATTEMPTS.add(value);
      String label = json.readValue(value, String.class);
      if ("temporaire".equals(label) && count(value) < 3) {
        throw new IllegalStateException("base indisponible");
      }
    }
  }
}
