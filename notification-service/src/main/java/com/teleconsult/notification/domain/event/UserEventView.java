package com.teleconsult.notification.domain.event;

import java.util.UUID;

/** Contrat : contracts/events/user-event.schema.json. */
public record UserEventView(
    UUID eventId,
    String eventType,
    UUID userId,
    String email,
    String displayName,
    boolean active) {}
