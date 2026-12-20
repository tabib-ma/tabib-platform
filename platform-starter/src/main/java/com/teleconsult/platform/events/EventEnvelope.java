package com.teleconsult.platform.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Enveloppe standard de tous les événements Kafka (ADR-07). Le payload ne contient que des
 * identifiants, des dates et des statuts : jamais de donnée de santé.
 *
 * @param <T> type du payload
 */
public record EventEnvelope<T>(
    UUID eventId,
    String eventType,
    int eventVersion,
    Instant occurredAt,
    String producer,
    String aggregateId,
    String correlationId,
    String causationId,
    T payload) {

  /** Valide les champs obligatoires. */
  public EventEnvelope {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(eventType, "eventType");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(producer, "producer");
    Objects.requireNonNull(aggregateId, "aggregateId");
    Objects.requireNonNull(payload, "payload");
    if (eventVersion < 1) {
      throw new IllegalArgumentException("eventVersion doit être >= 1");
    }
  }
}
