package com.teleconsult.platform.consumer;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Envoie un message en échec définitif vers {@code <topic>.dlq} (ADR-09). Contrat :
 * contracts/asyncapi/tabib-events.yaml. Seul le type de l'erreur est transmis, jamais son message.
 */
public class DeadLetterRouter {

  public static final String SUFFIX = ".dlq";
  public static final String ERROR_HEADER = "x-error-type";

  private static final Logger LOG = LoggerFactory.getLogger(DeadLetterRouter.class);
  private static final long SEND_TIMEOUT_SECONDS = 10;

  private final KafkaTemplate<String, String> kafka;
  private final Set<String> topicsWithoutDlq;

  public DeadLetterRouter(KafkaTemplate<String, String> kafka, Set<String> topicsWithoutDlq) {
    this.kafka = kafka;
    this.topicsWithoutDlq = Set.copyOf(topicsWithoutDlq);
  }

  /** Attend l'accusé de Kafka : si l'envoi échoue, le message d'origine sera relu. */
  public void route(ConsumerRecord<?, ?> source, Exception cause) {
    Throwable root = cause;
    while (root.getCause() != null) {
      root = root.getCause();
    }
    String error = root.getClass().getName();
    LOG.error(
        "Échec définitif {}-{}@{} : {}",
        source.topic(),
        source.partition(),
        source.offset(),
        error);
    if (topicsWithoutDlq.contains(source.topic())) {
      return;
    }
    ProducerRecord<String, String> dead =
        new ProducerRecord<>(
            source.topic() + SUFFIX, null, text(source.key()), text(source.value()));
    source.headers().forEach(dead.headers()::add);
    dead.headers().add(ERROR_HEADER, error.getBytes(StandardCharsets.UTF_8));
    kafka.send(dead).orTimeout(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS).join();
  }

  private static String text(Object value) {
    return value == null ? null : value.toString();
  }
}
