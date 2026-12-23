package com.teleconsult.doctor.profile.repository;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Acces aux fiches medecins. */
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, UUID> {

  @Query(
      """
      select distinct d from DoctorProfile d join d.specialties s
      where d.verificationStatus = com.teleconsult.doctor.profile.model.VerificationStatus.VERIFIED
        and (:specialty is null or s.code = :specialty)
      """)
  Page<DoctorProfile> searchVerified(String specialty, Pageable pageable);

  Optional<DoctorProfile> findByIdAndVerificationStatus(UUID id, VerificationStatus status);
}
