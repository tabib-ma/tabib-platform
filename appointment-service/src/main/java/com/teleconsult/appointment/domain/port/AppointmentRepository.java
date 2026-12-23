package com.teleconsult.appointment.domain.port;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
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

  List<AppointmentSnapshot> findSnapshotsForUser(UUID userId, int page, int size);

  long countForUser(UUID userId);

  List<AppointmentSnapshot> findActiveByDoctorBetween(UUID doctorId, Instant from, Instant to);

  List<AppointmentSnapshot> findBetween(Instant from, Instant to);

  boolean existsActiveForDoctor(UUID doctorId, TimeSlot slot);

  boolean existsActiveForPatient(UUID patientId, TimeSlot slot);
}
