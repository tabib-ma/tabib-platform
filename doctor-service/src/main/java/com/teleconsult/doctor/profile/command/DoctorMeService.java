package com.teleconsult.doctor.profile.command;

import com.teleconsult.doctor.profile.model.ConsultationMode;
import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.query.DoctorMeResponse;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.specialty.model.Specialty;
import com.teleconsult.doctor.specialty.repository.SpecialtyRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Espace medecin : consultation et mise a jour de sa propre fiche. */
@Service
public class DoctorMeService {

  private final DoctorProfileRepository profiles;
  private final SpecialtyRepository specialties;

  public DoctorMeService(DoctorProfileRepository profiles, SpecialtyRepository specialties) {
    this.profiles = profiles;
    this.specialties = specialties;
  }

  @Transactional(readOnly = true)
  public DoctorMeResponse me(UUID doctorId) {
    return DoctorMeResponse.from(load(doctorId));
  }

  /** Cree la fiche PENDING_REVIEW d'un medecin si elle n'existe pas encore. */
  @Transactional
  public void createPending(UUID userId, String displayName) {
    if (!profiles.existsById(userId)) {
      profiles.save(DoctorProfile.pending(userId, displayName));
    }
  }

  @Transactional
  public DoctorMeResponse update(
      UUID doctorId,
      String displayName,
      String bio,
      String licenseNumber,
      ConsultationMode consultationMode,
      Integer slotDurationMinutes,
      List<String> specialtyCodes) {
    DoctorProfile profile = load(doctorId);
    Set<Specialty> resolved = resolve(specialtyCodes);
    int duration =
        slotDurationMinutes != null ? slotDurationMinutes : profile.slotDurationMinutes();
    profile.updateProfile(displayName, bio, licenseNumber, consultationMode, duration, resolved);
    return DoctorMeResponse.from(profile);
  }

  private Set<Specialty> resolve(List<String> codes) {
    List<Specialty> found = specialties.findAllById(codes);
    if (found.size() != codes.size()) {
      throw new DoctorException(DoctorErrorCode.SPECIALTY_UNKNOWN, "Specialite inconnue.");
    }
    return new HashSet<>(found);
  }

  private DoctorProfile load(UUID doctorId) {
    return profiles.findById(doctorId).orElseThrow(DoctorMeService::notFound);
  }

  private static DoctorException notFound() {
    return new DoctorException(DoctorErrorCode.PROFILE_NOT_FOUND, "Fiche medecin introuvable.");
  }
}
