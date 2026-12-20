package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_REJECTED : statut REJECTED. */
public record AppointmentRejected(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_REJECTED";
  }

  @Override
  public String status() {
    return "REJECTED";
  }
}
