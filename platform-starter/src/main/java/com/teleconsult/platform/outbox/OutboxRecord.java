package com.teleconsult.platform.outbox;

import java.time.Instant;
import java.util.UUID;

/** Ligne de la table outbox : enveloppe JSON prête à publier ({@code sentAt} nul = en attente). */
public record OutboxRecord(
    UUID id, String topic, String key, String json, Instant createdAt, Instant sentAt) {}
