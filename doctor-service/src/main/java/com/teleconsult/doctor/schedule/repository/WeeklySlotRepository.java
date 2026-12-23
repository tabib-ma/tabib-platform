package com.teleconsult.doctor.schedule.repository;

import com.teleconsult.doctor.schedule.model.WeeklySlot;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acces aux plages hebdomadaires d'un medecin. */
public interface WeeklySlotRepository extends JpaRepository<WeeklySlot, UUID> {

  List<WeeklySlot> findByDoctorId(UUID doctorId);

  void deleteByDoctorId(UUID doctorId);
}
