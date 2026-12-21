package com.teleconsult.appointment.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Créneau [startAt, endAt[ en instants UTC. */
public record TimeSlot(Instant startAt, Instant endAt) {

  /** Vérifie que le créneau est bien formé. */
  public TimeSlot {
    Objects.requireNonNull(startAt, "startAt");
    Objects.requireNonNull(endAt, "endAt");
    if (!endAt.isAfter(startAt)) {
      throw new IllegalArgumentException("endAt doit être après startAt");
    }
  }

  /** Créneau qui commence à startAt et dure duration. */
  public static TimeSlot of(Instant startAt, Duration duration) {
    return new TimeSlot(startAt, startAt.plus(duration));
  }

  public boolean startsAfter(Instant now) {
    return startAt.isAfter(now);
  }

  /** Deux créneaux se chevauchent s'ils partagent un instant ; bord à bord ne chevauche pas. */
  public boolean overlaps(TimeSlot other) {
    return startAt.isBefore(other.endAt) && other.startAt.isBefore(endAt);
  }

  public Duration duration() {
    return Duration.between(startAt, endAt);
  }
}
