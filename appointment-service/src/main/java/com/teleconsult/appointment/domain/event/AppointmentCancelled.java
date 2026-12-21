package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_CANCELLED : statut CANCELLED. */
public record AppointmentCancelled(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_CANCELLED";
  }

  @Override
  public String status() {
    return "CANCELLED";
  }
}
