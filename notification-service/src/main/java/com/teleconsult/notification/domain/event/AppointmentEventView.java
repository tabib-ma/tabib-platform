package com.teleconsult.notification.domain.event;

import java.time.Instant;
import java.util.UUID;

/** Contrat : contracts/events/appointment-event.schema.json. */
public record AppointmentEventView(
    UUID eventId,
    String eventType,
    UUID appointmentId,
    UUID patientId,
    UUID doctorId,
    Instant startAt,
    String status) {

  /** Participant qui tient ce rôle ; USER n'existe que dans les user-events. */
  public UUID participant(RecipientRole role) {
    return switch (role) {
      case PATIENT -> patientId;
      case DOCTOR -> doctorId;
      case USER -> throw new IllegalArgumentException("USER hors d'un user-event");
    };
  }
}
