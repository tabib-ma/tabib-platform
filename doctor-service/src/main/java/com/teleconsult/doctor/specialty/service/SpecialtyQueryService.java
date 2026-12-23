package com.teleconsult.doctor.specialty.service;

import com.teleconsult.doctor.specialty.model.Specialty;
import com.teleconsult.doctor.specialty.repository.SpecialtyRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecture du referentiel des specialites. */
@Service
public class SpecialtyQueryService {

  private final SpecialtyRepository repository;

  public SpecialtyQueryService(SpecialtyRepository repository) {
    this.repository = repository;
  }

  /** Specialites actives, triees par nom. */
  @Transactional(readOnly = true)
  public List<SpecialtyResponse> listActive() {
    List<Specialty> specialties = repository.findByActiveTrueOrderByNameAsc();
    return specialties.stream().map(SpecialtyResponse::from).toList();
  }
}
