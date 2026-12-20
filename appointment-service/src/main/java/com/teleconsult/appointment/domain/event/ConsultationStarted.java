package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** CONSULTATION_STARTED : statut IN_PROGRESS. */
public record ConsultationStarted(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "CONSULTATION_STARTED";
  }

  @Override
  public String status() {
    return "IN_PROGRESS";
  }
}
