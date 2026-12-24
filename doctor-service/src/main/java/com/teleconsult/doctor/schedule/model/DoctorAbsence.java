package com.teleconsult.doctor.schedule.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Absence declaree d'un medecin (periode pendant laquelle aucun creneau n'est propose). */
@Entity
@Table(name = "doctor_absences")
public class DoctorAbsence {

  @Id private UUID id;

  @Column(name = "doctor_id", nullable = false)
  private UUID doctorId;

  @Column(name = "from_at", nullable = false)
  private Instant fromAt;

  @Column(name = "to_at", nullable = false)
  private Instant toAt;

  @Column private String reason;

  protected DoctorAbsence() {}

  public DoctorAbsence(UUID id, UUID doctorId, Instant fromAt, Instant toAt, String reason) {
    this.id = id;
    this.doctorId = doctorId;
    this.fromAt = fromAt;
    this.toAt = toAt;
    this.reason = reason;
  }

  public UUID id() {
    return id;
  }

  public String reason() {
    return reason;
  }

  public UUID doctorId() {
    return doctorId;
  }

  public Instant fromAt() {
    return fromAt;
  }

  public Instant toAt() {
    return toAt;
  }

  /** Vrai si l'intervalle [start, end) chevauche l'absence. */
  public boolean overlaps(Instant start, Instant end) {
    return start.isBefore(toAt) && end.isAfter(fromAt);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof DoctorAbsence absence && Objects.equals(id, absence.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
