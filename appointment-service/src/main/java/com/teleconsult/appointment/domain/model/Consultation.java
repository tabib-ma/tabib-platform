package com.teleconsult.appointment.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Téléconsultation d'un rendez-vous : salle Jitsi, début et fin. */
public final class Consultation {

  private final String roomName;
  private final Instant startedAt;
  private Instant endedAt;

  Consultation(String roomName, Instant startedAt, Instant endedAt) {
    if (roomName == null || roomName.isBlank()) {
      throw new IllegalArgumentException("roomName est obligatoire");
    }
    this.roomName = roomName;
    this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
    this.endedAt = endedAt;
  }

  /** Reconstruit une consultation lue en base. */
  public static Consultation restore(String roomName, Instant startedAt, Instant endedAt) {
    return new Consultation(roomName, startedAt, endedAt);
  }

  void end(Instant at) {
    this.endedAt = at;
  }

  public String roomName() {
    return roomName;
  }

  public Instant startedAt() {
    return startedAt;
  }

  public Optional<Instant> endedAt() {
    return Optional.ofNullable(endedAt);
  }
}
