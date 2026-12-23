package com.teleconsult.doctor.schedule.repository;

import com.teleconsult.doctor.schedule.model.DoctorAbsence;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acces aux absences d'un medecin. */
public interface DoctorAbsenceRepository extends JpaRepository<DoctorAbsence, UUID> {

  List<DoctorAbsence> findByDoctorId(UUID doctorId);
}
