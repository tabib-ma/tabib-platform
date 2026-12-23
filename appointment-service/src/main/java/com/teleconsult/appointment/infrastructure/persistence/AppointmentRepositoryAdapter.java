package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance : implemente le port de domaine avec Spring Data JPA. */
@Component
class AppointmentRepositoryAdapter implements AppointmentRepository {

  private static final List<AppointmentStatus> ACTIVE =
      List.of(
          AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.IN_PROGRESS);

  private final AppointmentJpaRepository jpa;

  AppointmentRepositoryAdapter(AppointmentJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  @Transactional
  public Appointment save(Appointment appointment) {
    AppointmentJpaEntity entity =
        jpa.findById(appointment.id()).orElseGet(() -> AppointmentMapper.newEntity(appointment));
    AppointmentMapper.apply(appointment, entity);
    return AppointmentMapper.toDomain(jpa.save(entity));
  }

  @Override
  public Optional<Appointment> findById(UUID id) {
    return jpa.findById(id).map(AppointmentMapper::toDomain);
  }

  @Override
  public Optional<AppointmentSnapshot> findSnapshot(UUID id) {
    return jpa.findById(id).map(AppointmentMapper::toSnapshot);
  }

  @Override
  public List<AppointmentSnapshot> findSnapshotsForUser(UUID userId, int page, int size) {
    return jpa.findByPatientIdOrDoctorIdOrderByStartAtDesc(
            userId, userId, PageRequest.of(page, size))
        .map(AppointmentMapper::toSnapshot)
        .getContent();
  }

  @Override
  public long countForUser(UUID userId) {
    return jpa.countByPatientIdOrDoctorId(userId, userId);
  }

  @Override
  public List<AppointmentSnapshot> findActiveByDoctorBetween(
      UUID doctorId, Instant from, Instant to) {
    return jpa.findActiveForDoctorBetween(doctorId, ACTIVE, from, to).stream()
        .map(AppointmentMapper::toSnapshot)
        .toList();
  }

  @Override
  public List<AppointmentSnapshot> findBetween(Instant from, Instant to) {
    return jpa.findByStartAtGreaterThanEqualAndStartAtLessThan(from, to).stream()
        .map(AppointmentMapper::toSnapshot)
        .toList();
  }

  @Override
  public boolean existsActiveForDoctor(UUID doctorId, TimeSlot slot) {
    return jpa.existsActiveForDoctor(doctorId, ACTIVE, slot.startAt(), slot.endAt());
  }

  @Override
  public boolean existsActiveForPatient(UUID patientId, TimeSlot slot) {
    return jpa.existsActiveForPatient(patientId, ACTIVE, slot.startAt(), slot.endAt());
  }
}
