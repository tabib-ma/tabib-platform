package com.teleconsult.appointment.application.query;

import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

/** Detail d'un rendez-vous : seule vue qui expose le motif, pour un participant ou un admin. */
public record AppointmentDetailResponse(
    UUID id,
    UUID patientId,
    UUID doctorId,
    String doctorName,
    Instant startAt,
    Instant endAt,
    AppointmentStatus status,
    Instant createdAt,
    String reason,
    String cancelReason) {

  public static AppointmentDetailResponse from(AppointmentSnapshot snapshot) {
    return from(snapshot, null);
  }

  public static AppointmentDetailResponse from(AppointmentSnapshot snapshot, String doctorName) {
    return new AppointmentDetailResponse(
        snapshot.id(),
        snapshot.patientId(),
        snapshot.doctorId(),
        doctorName,
        snapshot.startAt(),
        snapshot.endAt(),
        snapshot.status(),
        snapshot.createdAt(),
        snapshot.reason(),
        snapshot.cancelReason());
  }
}
