package com.teleconsult.doctor.profile.command;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'administration verifie ou refuse un medecin. */
@Service
public class DoctorVerificationService {

  private final DoctorProfileRepository repository;

  public DoctorVerificationService(DoctorProfileRepository repository) {
    this.repository = repository;
  }

  @Transactional
  public void verify(UUID doctorId, VerificationStatus status, String comment) {
    if (status != VerificationStatus.VERIFIED && status != VerificationStatus.REJECTED) {
      throw new DoctorException(
          DoctorErrorCode.ILLEGAL_VERIFICATION, "Statut de verification invalide.");
    }
    DoctorProfile profile =
        repository.findById(doctorId).orElseThrow(DoctorVerificationService::notFound);
    profile.applyVerification(status);
  }

  private static DoctorException notFound() {
    return new DoctorException(DoctorErrorCode.PROFILE_NOT_FOUND, "Medecin introuvable.");
  }
}
