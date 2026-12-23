package com.teleconsult.platform.outbox;

import com.teleconsult.platform.events.EventEnvelope;
import com.teleconsult.platform.events.EventEnvelopeFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Enregistre un événement dans l'outbox, dans la transaction métier (ADR-08). Contrat :
 * contracts/events/envelope.schema.json.
 */
public class OutboxEventPublisher {

  private final EventEnvelopeFactory envelopes;
  private final OutboxRepository outbox;
  private final JsonMapper json;

  public OutboxEventPublisher(
      EventEnvelopeFactory envelopes, OutboxRepository outbox, JsonMapper json) {
    this.envelopes = envelopes;
    this.outbox = outbox;
    this.json = json;
  }

  /** Refuse d'écrire hors transaction : l'événement doit vivre ou mourir avec l'effet métier. */
  public <E> void publish(EventMapper<E> mapper, E event) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("publish() exige une transaction active");
    }
    EventEnvelope<Object> envelope =
        envelopes.wrap(
            mapper.eventType(event),
            mapper.eventVersion(event),
            mapper.aggregateId(event),
            mapper.payload(event));
    outbox.insert(
        new OutboxRecord(
            envelope.eventId(),
            mapper.topic(event),
            envelope.aggregateId(),
            json.writeValueAsString(envelope),
            envelope.occurredAt(),
            null));
  }
}
