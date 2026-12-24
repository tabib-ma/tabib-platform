package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance : implemente le port de domaine avec Spring Data JPA. */
@Component
class AppointmentRepositoryAdapter implements AppointmentRepository {

  private static final List<AppointmentStatus> ACTIVE =
      List.of(
          AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.IN_PROGRESS);

  private static final String ACTIVE_SLOT_INDEX = "uq_doctor_slot_active";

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
    try {
      return AppointmentMapper.toDomain(jpa.saveAndFlush(entity));
    } catch (DataIntegrityViolationException ex) {
      if (String.valueOf(ex.getMostSpecificCause().getMessage()).contains(ACTIVE_SLOT_INDEX)) {
        throw new AppointmentException(
            AppointmentErrorCode.SLOT_TAKEN, "Ce créneau vient d'être réservé.");
      }
      throw ex;
    } catch (OptimisticLockingFailureException ex) {
      throw new AppointmentException(
          AppointmentErrorCode.ILLEGAL_TRANSITION, "Le rendez-vous vient d'être modifié.");
    }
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
  public List<AppointmentSnapshot> findSnapshotsForUser(
      UUID userId, AppointmentStatus status, int page, int size) {
    return jpa.findForUser(userId, statuses(status), PageRequest.of(page, size)).stream()
        .map(AppointmentMapper::toSnapshot)
        .toList();
  }

  @Override
  public long countForUser(UUID userId, AppointmentStatus status) {
    return jpa.countForUser(userId, statuses(status));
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
  public List<Appointment> findConfirmedStartingBetween(Instant from, Instant to) {
    return jpa
        .findByStatusAndStartAtGreaterThanEqualAndStartAtLessThan(
            AppointmentStatus.CONFIRMED, from, to)
        .stream()
        .map(AppointmentMapper::toDomain)
        .toList();
  }

  @Override
  public List<Appointment> findConfirmedStartingBefore(Instant threshold) {
    return jpa.findByStatusAndStartAtLessThan(AppointmentStatus.CONFIRMED, threshold).stream()
        .map(AppointmentMapper::toDomain)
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

  private static List<AppointmentStatus> statuses(AppointmentStatus status) {
    return status == null ? List.of(AppointmentStatus.values()) : List.of(status);
  }
}
