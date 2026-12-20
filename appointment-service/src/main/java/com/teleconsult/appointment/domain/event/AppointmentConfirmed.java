package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_CONFIRMED : statut CONFIRMED. */
public record AppointmentConfirmed(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_CONFIRMED";
  }

  @Override
  public String status() {
    return "CONFIRMED";
  }
}
