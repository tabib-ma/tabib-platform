package com.teleconsult.doctor.schedule.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

/** Plage hebdomadaire d'ouverture d'un medecin (un jour, une heure de debut et de fin). */
@Entity
@Table(name = "weekly_slots")
public class WeeklySlot {

  @Id private UUID id;

  @Column(name = "doctor_id", nullable = false)
  private UUID doctorId;

  @Enumerated(EnumType.STRING)
  @Column(name = "day_of_week", nullable = false)
  private DayOfWeek dayOfWeek;

  @Column(name = "start_time", nullable = false)
  private LocalTime startTime;

  @Column(name = "end_time", nullable = false)
  private LocalTime endTime;

  protected WeeklySlot() {}

  public WeeklySlot(
      UUID id, UUID doctorId, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {
    this.id = id;
    this.doctorId = doctorId;
    this.dayOfWeek = dayOfWeek;
    this.startTime = startTime;
    this.endTime = endTime;
  }

  public UUID id() {
    return id;
  }

  public UUID doctorId() {
    return doctorId;
  }

  public DayOfWeek dayOfWeek() {
    return dayOfWeek;
  }

  public LocalTime startTime() {
    return startTime;
  }

  public LocalTime endTime() {
    return endTime;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof WeeklySlot slot && Objects.equals(id, slot.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
