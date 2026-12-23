package com.teleconsult.doctor.specialty.repository;

import com.teleconsult.doctor.specialty.model.Specialty;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Acces au referentiel des specialites. */
public interface SpecialtyRepository extends JpaRepository<Specialty, String> {

  List<Specialty> findByActiveTrueOrderByNameAsc();

  @Query(
      value = "SELECT EXISTS (SELECT 1 FROM doctor_specialties WHERE specialty_code = :code)",
      nativeQuery = true)
  boolean isInUse(String code);
}
