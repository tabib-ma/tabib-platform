package com.teleconsult.notification.domain.model;

import java.util.UUID;

/** Entrée de l'annuaire local, tenue par user-events. */
public record Recipient(UUID userId, String displayName, String email, boolean active) {}
