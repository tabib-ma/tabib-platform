package com.teleconsult.appointment.application.query;

import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

/** Ligne de liste d'un rendez-vous : jamais le motif (donnee de sante). */
public record AppointmentViewResponse(
    UUID id,
    UUID patientId,
    UUID doctorId,
    String doctorName,
    Instant startAt,
    Instant endAt,
    AppointmentStatus status,
    Instant createdAt) {

  public static AppointmentViewResponse from(AppointmentSnapshot snapshot) {
    return from(snapshot, null);
  }

  public static AppointmentViewResponse from(AppointmentSnapshot snapshot, String doctorName) {
    return new AppointmentViewResponse(
        snapshot.id(),
        snapshot.patientId(),
        snapshot.doctorId(),
        doctorName,
        snapshot.startAt(),
        snapshot.endAt(),
        snapshot.status(),
        snapshot.createdAt());
  }
}
