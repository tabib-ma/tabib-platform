package com.teleconsult.platform.outbox;

import java.time.Clock;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Publie l'outbox sur Kafka, au moins une fois et dans l'ordre (ADR-08). Un arrêt entre l'envoi et
 * le marquage renvoie le même eventId : le consommateur idempotent l'ignore. Contrat :
 * contracts/asyncapi/tabib-events.yaml.
 */
public class KafkaOutboxRelay {

  private static final Logger LOG = LoggerFactory.getLogger(KafkaOutboxRelay.class);
  private static final int BATCH_SIZE = 50;
  private static final long SEND_TIMEOUT_SECONDS = 10;

  private final OutboxRepository outbox;
  private final KafkaTemplate<String, String> kafka;
  private final TransactionOperations transaction;
  private final Clock clock;

  public KafkaOutboxRelay(
      OutboxRepository outbox,
      KafkaTemplate<String, String> kafka,
      TransactionOperations transaction,
      Clock clock) {
    this.outbox = outbox;
    this.kafka = kafka;
    this.transaction = transaction;
    this.clock = clock;
  }

  /** Publie un lot ; une seule instance à la fois, sinon l'ordre par agrégat serait perdu. */
  @Scheduled(
      initialDelayString = "${platform.outbox.poll-delay-ms:500}",
      fixedDelayString = "${platform.outbox.poll-delay-ms:500}")
  public void relay() {
    transaction.executeWithoutResult(status -> {
      if (outbox.tryLockRelay()) {
        relayBatch();
      }
    });
  }

  private void relayBatch() {
    for (OutboxRecord row : outbox.findPending(BATCH_SIZE)) {
      try {
        kafka
            .send(row.topic(), row.key(), row.json())
            .orTimeout(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .join();
      } catch (KafkaException | CompletionException e) {
        // On s'arrête au premier échec pour garder l'ordre ; les suivants restent en attente.
        LOG.warn("Événement {} non publié sur {}, nouvel essai", row.id(), row.topic(), e);
        return;
      }
      outbox.markSent(row.id(), clock.instant());
    }
  }
}
