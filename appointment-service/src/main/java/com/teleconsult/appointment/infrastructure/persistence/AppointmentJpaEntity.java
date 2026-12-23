package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.model.AppointmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Entite JPA du rendez-vous, confinee a l'adaptateur de persistance (onion). */
@Entity
@Table(name = "appointments")
public class AppointmentJpaEntity {

  @Id private UUID id;

  @Column(name = "patient_id", nullable = false)
  private UUID patientId;

  @Column(name = "doctor_id", nullable = false)
  private UUID doctorId;

  @Column(name = "start_at", nullable = false)
  private Instant startAt;

  @Column(name = "end_at", nullable = false)
  private Instant endAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private AppointmentStatus status;

  @Convert(converter = ReasonCipher.class)
  @Column(columnDefinition = "text")
  private String reason;

  @Convert(converter = ReasonCipher.class)
  @Column(name = "cancel_reason", columnDefinition = "text")
  private String cancelReason;

  @Column(name = "reminder_sent_at")
  private Instant reminderSentAt;

  @Column(name = "consultation_room", length = 120)
  private String consultationRoom;

  @Column(name = "consultation_started_at")
  private Instant consultationStartedAt;

  @Column(name = "consultation_ended_at")
  private Instant consultationEndedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  /** Nul avant l'insertion : Spring Data distingue ainsi une création d'une modification. */
  @Version private Long version;

  protected AppointmentJpaEntity() {}

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public UUID getPatientId() {
    return patientId;
  }

  public void setPatientId(UUID patientId) {
    this.patientId = patientId;
  }

  public UUID getDoctorId() {
    return doctorId;
  }

  public void setDoctorId(UUID doctorId) {
    this.doctorId = doctorId;
  }

  public Instant getStartAt() {
    return startAt;
  }

  public void setStartAt(Instant startAt) {
    this.startAt = startAt;
  }

  public Instant getEndAt() {
    return endAt;
  }

  public void setEndAt(Instant endAt) {
    this.endAt = endAt;
  }

  public AppointmentStatus getStatus() {
    return status;
  }

  public void setStatus(AppointmentStatus status) {
    this.status = status;
  }

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }

  public String getCancelReason() {
    return cancelReason;
  }

  public void setCancelReason(String cancelReason) {
    this.cancelReason = cancelReason;
  }

  public Instant getReminderSentAt() {
    return reminderSentAt;
  }

  public void setReminderSentAt(Instant reminderSentAt) {
    this.reminderSentAt = reminderSentAt;
  }

  public String getConsultationRoom() {
    return consultationRoom;
  }

  public void setConsultationRoom(String consultationRoom) {
    this.consultationRoom = consultationRoom;
  }

  public Instant getConsultationStartedAt() {
    return consultationStartedAt;
  }

  public void setConsultationStartedAt(Instant consultationStartedAt) {
    this.consultationStartedAt = consultationStartedAt;
  }

  public Instant getConsultationEndedAt() {
    return consultationEndedAt;
  }

  public void setConsultationEndedAt(Instant consultationEndedAt) {
    this.consultationEndedAt = consultationEndedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
