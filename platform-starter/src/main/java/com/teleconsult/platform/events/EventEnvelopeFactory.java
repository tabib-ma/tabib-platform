package com.teleconsult.platform.events;

import com.teleconsult.platform.correlation.CorrelationIdFilter;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.MDC;

/**
 * Construit l'enveloppe des événements publiés. Contrat : contracts/events/envelope.schema.json.
 */
public class EventEnvelopeFactory {

  private final String producer;
  private final Clock clock;

  public EventEnvelopeFactory(String producer, Clock clock) {
    this.producer = producer;
    this.clock = clock;
  }

  /** Enveloppe le payload ; le correlationId vient du MDC de la requête en cours. */
  public <T> EventEnvelope<T> wrap(String type, int version, String aggregateId, T payload) {
    return new EventEnvelope<>(
        UUID.randomUUID(),
        type,
        version,
        clock.instant().truncatedTo(ChronoUnit.MILLIS),
        producer,
        aggregateId,
        MDC.get(CorrelationIdFilter.MDC_KEY),
        null,
        payload);
  }
}
