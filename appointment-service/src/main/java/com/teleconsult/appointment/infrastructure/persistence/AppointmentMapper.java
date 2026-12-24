package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.Consultation;
import com.teleconsult.appointment.domain.model.TimeSlot;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Conversion entre l'agregat de domaine et l'entite JPA, confinee a la persistance. */
final class AppointmentMapper {

  private AppointmentMapper() {}

  static AppointmentJpaEntity newEntity(Appointment appointment) {
    AppointmentJpaEntity entity = new AppointmentJpaEntity();
    entity.setId(appointment.id());
    entity.setPatientId(appointment.patientId());
    entity.setDoctorId(appointment.doctorId());
    entity.setStartAt(appointment.slot().startAt());
    entity.setEndAt(appointment.slot().endAt());
    entity.setReason(appointment.reason().orElse(null));
    // Précision de PostgreSQL : la réponse est la même avant et après relecture.
    entity.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
    apply(appointment, entity);
    return entity;
  }

  static void apply(Appointment appointment, AppointmentJpaEntity entity) {
    entity.setStatus(appointment.status());
    entity.setCancelReason(appointment.cancelReason().orElse(null));
    entity.setReminderSentAt(appointment.reminderSentAt().orElse(null));
    Consultation consultation = appointment.consultation().orElse(null);
    if (consultation == null) {
      entity.setConsultationRoom(null);
      entity.setConsultationStartedAt(null);
      entity.setConsultationEndedAt(null);
    } else {
      entity.setConsultationRoom(consultation.roomName());
      entity.setConsultationStartedAt(consultation.startedAt());
      entity.setConsultationEndedAt(consultation.endedAt().orElse(null));
    }
  }

  static Appointment toDomain(AppointmentJpaEntity entity) {
    Consultation consultation =
        entity.getConsultationRoom() == null
            ? null
            : Consultation.restore(
                entity.getConsultationRoom(),
                entity.getConsultationStartedAt(),
                entity.getConsultationEndedAt());
    return Appointment.restore(
        entity.getId(),
        entity.getPatientId(),
        entity.getDoctorId(),
        new TimeSlot(entity.getStartAt(), entity.getEndAt()),
        entity.getReason(),
        entity.getStatus(),
        entity.getCancelReason(),
        entity.getReminderSentAt(),
        consultation);
  }

  static AppointmentSnapshot toSnapshot(AppointmentJpaEntity entity) {
    return new AppointmentSnapshot(
        entity.getId(),
        entity.getPatientId(),
        entity.getDoctorId(),
        entity.getStartAt(),
        entity.getEndAt(),
        entity.getStatus(),
        entity.getReason(),
        entity.getCancelReason(),
        entity.getCreatedAt());
  }
}
