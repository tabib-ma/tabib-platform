package com.teleconsult.doctor.profile.command;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.query.DoctorMeResponse;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * L'administration verifie ou refuse un medecin. Contrats :
 * contracts/http/doctor/verification-request.schema.json,
 * contracts/http/doctor/doctor-me.schema.json.
 */
@Service
public class DoctorVerificationService {

  private final DoctorProfileRepository repository;

  public DoctorVerificationService(DoctorProfileRepository repository) {
    this.repository = repository;
  }

  @Transactional
  public DoctorMeResponse verify(UUID doctorId, VerificationStatus status, String comment) {
    if (status != VerificationStatus.VERIFIED && status != VerificationStatus.REJECTED) {
      throw new DoctorException(
          DoctorErrorCode.ILLEGAL_VERIFICATION, "Statut de verification invalide.");
    }
    DoctorProfile profile =
        repository.findById(doctorId).orElseThrow(DoctorVerificationService::notFound);
    if (profile.verificationStatus() == VerificationStatus.DEACTIVATED) {
      throw new DoctorException(
          DoctorErrorCode.ILLEGAL_VERIFICATION, "Transition impossible depuis DEACTIVATED.");
    }
    profile.applyVerification(status);
    return DoctorMeResponse.from(repository.saveAndFlush(profile));
  }

  private static DoctorException notFound() {
    return new DoctorException(DoctorErrorCode.PROFILE_NOT_FOUND, "Medecin introuvable.");
  }
}
