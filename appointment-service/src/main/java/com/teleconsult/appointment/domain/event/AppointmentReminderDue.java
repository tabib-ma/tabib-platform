package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/** APPOINTMENT_REMINDER_DUE : statut CONFIRMED. */
public record AppointmentReminderDue(
    UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, Instant occurredAt)
    implements AppointmentEvent {

  @Override
  public String type() {
    return "APPOINTMENT_REMINDER_DUE";
  }

  @Override
  public String status() {
    return "CONFIRMED";
  }
}
