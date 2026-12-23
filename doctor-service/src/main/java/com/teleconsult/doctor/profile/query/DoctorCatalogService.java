package com.teleconsult.doctor.profile.query;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Recherche publique des medecins VERIFIED et lecture de leur fiche. */
@Service
public class DoctorCatalogService {

  private static final int MAX_SIZE = 50;

  private final DoctorProfileRepository repository;

  public DoctorCatalogService(DoctorProfileRepository repository) {
    this.repository = repository;
  }

  /** Page de medecins VERIFIED, filtrable par specialite. */
  @Transactional(readOnly = true)
  public DoctorPageResponse search(String specialty, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    Pageable pageable = PageRequest.of(safePage, safeSize);
    Page<DoctorProfile> result = repository.searchVerified(blankToNull(specialty), pageable);
    List<DoctorProfile> doctors = result.getContent();
    List<DoctorCardResponse> content = doctors.stream().map(DoctorCardResponse::from).toList();
    return new DoctorPageResponse(content, safePage, safeSize, result.getTotalElements());
  }

  /** Fiche publique d'un medecin VERIFIED. */
  @Transactional(readOnly = true)
  public DoctorProfileResponse profile(UUID id) {
    Optional<DoctorProfile> found =
        repository.findByIdAndVerificationStatus(id, VerificationStatus.VERIFIED);
    return found.map(DoctorProfileResponse::from).orElseThrow(DoctorCatalogService::notFound);
  }

  private static DoctorException notFound() {
    return new DoctorException(DoctorErrorCode.NOT_FOUND, "Medecin introuvable.");
  }

  private static String blankToNull(String value) {
    return (value == null || value.isBlank()) ? null : value;
  }
}
