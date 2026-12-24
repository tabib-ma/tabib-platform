package com.teleconsult.doctor.profile.query;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecture des fiches a verifier par l'administration. Contrat :
 * contracts/http/doctor/doctor-verification-page.schema.json.
 */
@Service
public class DoctorVerificationQueryService {

  private static final Sort DEFAULT_SORT =
      Sort.by(Sort.Order.asc("displayName"), Sort.Order.asc("id"));

  private final DoctorProfileRepository repository;

  public DoctorVerificationQueryService(DoctorProfileRepository repository) {
    this.repository = repository;
  }

  /** Page triee par nom puis id ; sans statut, toutes les fiches. */
  @Transactional(readOnly = true)
  public DoctorVerificationPageResponse list(VerificationStatus status, int page, int size) {
    Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
    Page<DoctorProfile> result =
        status == null
            ? repository.findAll(pageable)
            : repository.findByVerificationStatus(status, pageable);
    return new DoctorVerificationPageResponse(
        result.map(DoctorMeResponse::from).getContent(), page, size, result.getTotalElements());
  }
}
