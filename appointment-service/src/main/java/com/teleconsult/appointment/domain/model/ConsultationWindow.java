package com.teleconsult.appointment.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Fenêtre de téléconsultation : de {@code before} avant le début à {@code after} après. Après la
 * fenêtre sans démarrage, le rendez-vous passe en NO_SHOW (doc §7.2, §7.8).
 */
public record ConsultationWindow(Duration before, Duration after) {

  /** Vérifie que les durées sont positives ou nulles. */
  public ConsultationWindow {
    Objects.requireNonNull(before, "before");
    Objects.requireNonNull(after, "after");
    if (before.isNegative() || after.isNegative()) {
      throw new IllegalArgumentException("Les durées de la fenêtre ne peuvent pas être négatives");
    }
  }

  public static ConsultationWindow standard() {
    return new ConsultationWindow(Duration.ofMinutes(10), Duration.ofMinutes(30));
  }

  public Instant opensAt(TimeSlot slot) {
    return slot.startAt().minus(before);
  }

  public Instant closesAt(TimeSlot slot) {
    return slot.startAt().plus(after);
  }

  /** Vrai si now est dans [ouverture, fermeture]. */
  public boolean isOpen(TimeSlot slot, Instant now) {
    return !now.isBefore(opensAt(slot)) && !now.isAfter(closesAt(slot));
  }
}
