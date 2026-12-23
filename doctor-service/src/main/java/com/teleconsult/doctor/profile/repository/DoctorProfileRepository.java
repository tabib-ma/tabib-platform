package com.teleconsult.doctor.profile.repository;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Acces aux fiches medecins. */
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, UUID> {

  Page<DoctorProfile> findByVerificationStatus(VerificationStatus status, Pageable pageable);

  @Query(
      """
      select d from DoctorProfile d
      where d.verificationStatus = :status
        and exists (select 1 from d.specialties s where s.code = :specialty)
      """)
  Page<DoctorProfile> findByVerificationStatusAndSpecialty(
      VerificationStatus status, String specialty, Pageable pageable);

  Optional<DoctorProfile> findByIdAndVerificationStatus(UUID id, VerificationStatus status);

  @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
  @Query("select d from DoctorProfile d where d.id = :id")
  Optional<DoctorProfile> findByIdForScheduleUpdate(UUID id);
}
