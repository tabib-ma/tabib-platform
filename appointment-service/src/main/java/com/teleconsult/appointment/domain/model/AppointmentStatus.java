package com.teleconsult.appointment.domain.model;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import java.util.Set;

/** Cycle de vie d'un rendez-vous (pattern State, doc §7.2). */
public enum AppointmentStatus {
  PENDING,
  CONFIRMED,
  REJECTED,
  CANCELLED,
  IN_PROGRESS,
  COMPLETED,
  NO_SHOW;

  /** Statuts suivants autorisés. */
  public Set<AppointmentStatus> next() {
    return switch (this) {
      case PENDING -> Set.of(CONFIRMED, REJECTED, CANCELLED);
      case CONFIRMED -> Set.of(CANCELLED, IN_PROGRESS, NO_SHOW);
      case IN_PROGRESS -> Set.of(COMPLETED);
      case REJECTED, CANCELLED, COMPLETED, NO_SHOW -> Set.of();
    };
  }

  /** Vrai si le créneau reste occupé (compte pour l'index unique et les chevauchements). */
  public boolean holdsSlot() {
    return this == PENDING || this == CONFIRMED || this == IN_PROGRESS;
  }

  /** Renvoie le statut cible, ou lève APPT_ILLEGAL_TRANSITION. */
  public AppointmentStatus transitionTo(AppointmentStatus target) {
    if (!next().contains(target)) {
      throw new AppointmentException(
          AppointmentErrorCode.ILLEGAL_TRANSITION,
          "Transition impossible de " + this + " vers " + target + ".");
    }
    return target;
  }
}
