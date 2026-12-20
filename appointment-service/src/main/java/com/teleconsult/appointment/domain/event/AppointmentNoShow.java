package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_NO_SHOW : statut NO_SHOW. */
public record AppointmentNoShow(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_NO_SHOW";
  }

  @Override
  public String status() {
    return "NO_SHOW";
  }
}
