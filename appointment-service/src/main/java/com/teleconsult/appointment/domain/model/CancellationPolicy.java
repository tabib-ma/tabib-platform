package com.teleconsult.appointment.domain.model;

import java.time.Instant;

/** Règle d'annulation d'un rendez-vous confirmé (Strategy, doc §7.2). */
public interface CancellationPolicy {

  boolean canCancel(TimeSlot slot, Instant now);
}
