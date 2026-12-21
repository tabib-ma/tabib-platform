package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_CREATED : statut PENDING. */
public record AppointmentCreated(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_CREATED";
  }

  @Override
  public String status() {
    return "PENDING";
  }
}
