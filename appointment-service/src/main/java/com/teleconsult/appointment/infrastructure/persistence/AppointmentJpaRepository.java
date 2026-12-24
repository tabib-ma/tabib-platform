package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.model.AppointmentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AppointmentJpaRepository extends JpaRepository<AppointmentJpaEntity, UUID> {

  @Query(
      """
      select a from AppointmentJpaEntity a
      where (a.patientId = :userId or a.doctorId = :userId) and a.status in :statuses
      order by a.startAt desc, a.id
      """)
  List<AppointmentJpaEntity> findForUser(
      @Param("userId") UUID userId,
      @Param("statuses") List<AppointmentStatus> statuses,
      Pageable pageable);

  @Query(
      """
      select count(a) from AppointmentJpaEntity a
      where (a.patientId = :userId or a.doctorId = :userId) and a.status in :statuses
      """)
  long countForUser(
      @Param("userId") UUID userId, @Param("statuses") List<AppointmentStatus> statuses);

  List<AppointmentJpaEntity> findByStartAtGreaterThanEqualAndStartAtLessThan(
      Instant from, Instant to);

  List<AppointmentJpaEntity> findByStatusAndStartAtGreaterThanEqualAndStartAtLessThan(
      AppointmentStatus status, Instant from, Instant to);

  List<AppointmentJpaEntity> findByStatusAndStartAtLessThan(
      AppointmentStatus status, Instant threshold);

  @Query(
      "select a from AppointmentJpaEntity a where a.doctorId = :doctorId and a.status in :statuses"
          + " and a.startAt < :toExclusive and a.endAt > :fromExclusive order by a.startAt")
  List<AppointmentJpaEntity> findActiveForDoctorBetween(
      @Param("doctorId") UUID doctorId,
      @Param("statuses") List<AppointmentStatus> statuses,
      @Param("fromExclusive") Instant fromExclusive,
      @Param("toExclusive") Instant toExclusive);

  @Query(
      "select (count(a) > 0) from AppointmentJpaEntity a where a.doctorId = :doctorId and a.status"
          + " in :statuses and a.startAt < :toExclusive and a.endAt > :fromExclusive")
  boolean existsActiveForDoctor(
      @Param("doctorId") UUID doctorId,
      @Param("statuses") List<AppointmentStatus> statuses,
      @Param("fromExclusive") Instant fromExclusive,
      @Param("toExclusive") Instant toExclusive);

  @Query(
      "select (count(a) > 0) from AppointmentJpaEntity a where a.patientId = :patientId and"
          + " a.status in :statuses and a.startAt < :toExclusive and a.endAt > :fromExclusive")
  boolean existsActiveForPatient(
      @Param("patientId") UUID patientId,
      @Param("statuses") List<AppointmentStatus> statuses,
      @Param("fromExclusive") Instant fromExclusive,
      @Param("toExclusive") Instant toExclusive);
}
