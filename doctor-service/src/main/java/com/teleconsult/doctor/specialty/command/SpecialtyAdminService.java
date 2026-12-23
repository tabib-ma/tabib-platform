package com.teleconsult.doctor.specialty.command;

import com.teleconsult.doctor.specialty.model.Specialty;
import com.teleconsult.doctor.specialty.repository.SpecialtyRepository;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestion administrative des specialites : creation et mise a jour. */
@Service
public class SpecialtyAdminService {

  private final SpecialtyRepository repository;

  public SpecialtyAdminService(SpecialtyRepository repository) {
    this.repository = repository;
  }

  @Transactional
  public SpecialtyResponse create(String code, String name, boolean active) {
    if (repository.existsById(code)) {
      throw new DoctorException(DoctorErrorCode.SPECIALTY_TAKEN, "Cette specialite existe deja.");
    }
    return SpecialtyResponse.from(repository.save(new Specialty(code, name, active)));
  }

  @Transactional
  public SpecialtyResponse update(String code, String name, boolean active) {
    Specialty specialty = repository.findById(code).orElseThrow(SpecialtyAdminService::unknown);
    specialty.rename(name);
    specialty.setActive(active);
    return SpecialtyResponse.from(specialty);
  }

  private static DoctorException unknown() {
    return new DoctorException(DoctorErrorCode.SPECIALTY_UNKNOWN, "Specialite inconnue.");
  }
}
