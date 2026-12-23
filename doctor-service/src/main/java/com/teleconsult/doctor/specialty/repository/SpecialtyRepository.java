package com.teleconsult.doctor.specialty.repository;

import com.teleconsult.doctor.specialty.model.Specialty;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acces au referentiel des specialites. */
public interface SpecialtyRepository extends JpaRepository<Specialty, String> {

  List<Specialty> findByActiveTrueOrderByNameAsc();
}
