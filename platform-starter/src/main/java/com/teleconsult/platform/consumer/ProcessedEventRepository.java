package com.teleconsult.platform.consumer;

import java.util.UUID;

/** Mémoire des événements déjà traités (table processed_events), pour l'idempotence (ADR-09). */
public interface ProcessedEventRepository {

  boolean exists(UUID eventId);

  void markProcessed(UUID eventId);
}
