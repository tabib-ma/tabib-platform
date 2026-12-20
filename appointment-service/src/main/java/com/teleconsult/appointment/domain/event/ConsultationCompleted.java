package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** CONSULTATION_COMPLETED : statut COMPLETED. */
public record ConsultationCompleted(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "CONSULTATION_COMPLETED";
  }

  @Override
  public String status() {
    return "COMPLETED";
  }
}
