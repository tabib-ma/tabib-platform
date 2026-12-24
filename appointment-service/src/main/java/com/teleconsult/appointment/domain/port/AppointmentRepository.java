package com.teleconsult.appointment.domain.port;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.TimeSlot;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de persistance des rendez-vous (cote ecriture avec l'agregat, cote lecture avec snapshot).
 */
public interface AppointmentRepository {

  Appointment save(Appointment appointment);

  Optional<Appointment> findById(UUID id);

  Optional<AppointmentSnapshot> findSnapshot(UUID id);

  /** Rendez-vous où l'utilisateur est patient ou médecin ; statut nul : tous les statuts. */
  List<AppointmentSnapshot> findSnapshotsForUser(
      UUID userId, AppointmentStatus status, int page, int size);

  long countForUser(UUID userId, AppointmentStatus status);

  List<AppointmentSnapshot> findActiveByDoctorBetween(UUID doctorId, Instant from, Instant to);

  List<AppointmentSnapshot> findBetween(Instant from, Instant to);

  /** Rendez-vous confirmés dont le début tombe dans [from, to) : base des rappels. */
  List<Appointment> findConfirmedStartingBetween(Instant from, Instant to);

  /** Rendez-vous confirmés dont le début est antérieur au seuil : base des absences (no-show). */
  List<Appointment> findConfirmedStartingBefore(Instant threshold);

  boolean existsActiveForDoctor(UUID doctorId, TimeSlot slot);

  boolean existsActiveForPatient(UUID patientId, TimeSlot slot);
}
