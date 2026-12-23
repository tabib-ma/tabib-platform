package com.teleconsult.doctor.schedule.query;

import com.teleconsult.doctor.schedule.model.DoctorAbsence;
import java.time.Instant;
import java.util.UUID;

/** Absence enregistree d'un medecin. */
public record AbsenceResponse(UUID id, Instant from, Instant to, String reason) {

  public static AbsenceResponse from(DoctorAbsence absence) {
    return new AbsenceResponse(absence.id(), absence.fromAt(), absence.toAt(), absence.reason());
  }
}
