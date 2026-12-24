package com.teleconsult.appointment.application.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorDirectoryPort;
import com.teleconsult.appointment.domain.port.ReadAuditPort;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AppointmentQueriesTest {

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();
  private static final UUID OTHER = UUID.randomUUID();
  private static final Instant START = Instant.parse("2027-01-15T09:30:00Z");
  private static final Instant END = Instant.parse("2027-01-15T10:00:00Z");
  private static final Instant CREATED = Instant.parse("2027-01-10T08:00:00Z");

  private final AppointmentRepository repository = mock(AppointmentRepository.class);
  private final DoctorDirectoryPort doctors = mock(DoctorDirectoryPort.class);
  private final ReadAuditPort audit = mock(ReadAuditPort.class);

  private static AppointmentSnapshot snapshot(UUID id, AppointmentStatus status) {
    return new AppointmentSnapshot(id, PATIENT, DOCTOR, START, END, status, "motif", null, CREATED);
  }

  @Test
  void listeLesRendezVousDuPatient() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    AppointmentSnapshot snap = snapshot(UUID.randomUUID(), AppointmentStatus.CONFIRMED);
    when(repository.findSnapshotsForUser(PATIENT, null, 0, 20)).thenReturn(List.of(snap));
    when(repository.countForUser(PATIENT, null)).thenReturn(1L);
    when(doctors.displayName(DOCTOR)).thenReturn(Optional.of("Dr Alice Martin"));

    AppointmentPageResponse page = service.myAppointments(PATIENT, null, 0, 20);

    assertThat(page.content()).hasSize(1);
    assertThat(page.totalElements()).isEqualTo(1L);
    assertThat(page.content().get(0).doctorId()).isEqualTo(DOCTOR);
    assertThat(page.content().get(0).doctorName()).isEqualTo("Dr Alice Martin");
    verify(audit).recordListRead(PATIENT);
  }

  @Test
  void detailPourUnParticipantExposeLeMotif() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    UUID id = UUID.randomUUID();
    AppointmentSnapshot snap = snapshot(id, AppointmentStatus.PENDING);
    when(repository.findSnapshot(id)).thenReturn(Optional.of(snap));

    when(doctors.displayName(DOCTOR)).thenReturn(Optional.of("Dr Alice Martin"));

    AppointmentDetailResponse detail = service.detail(PATIENT, false, id);

    assertThat(detail.reason()).isEqualTo("motif");
    assertThat(detail.doctorName()).isEqualTo("Dr Alice Martin");
    assertThat(detail.id()).isEqualTo(id);
    verify(audit).recordDetailRead(PATIENT, id, false);
  }

  @Test
  void detailInterditAUnNonParticipant() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    UUID id = UUID.randomUUID();
    AppointmentSnapshot snap = snapshot(id, AppointmentStatus.PENDING);
    when(repository.findSnapshot(id)).thenReturn(Optional.of(snap));

    assertThatThrownBy(() -> service.detail(OTHER, false, id))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void detailAutorisePourUnAdmin() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    UUID id = UUID.randomUUID();
    AppointmentSnapshot snap = snapshot(id, AppointmentStatus.PENDING);
    when(repository.findSnapshot(id)).thenReturn(Optional.of(snap));

    AppointmentDetailResponse detail = service.detail(OTHER, true, id);

    assertThat(detail.id()).isEqualTo(id);
  }

  @Test
  void detailIntrouvable() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    UUID id = UUID.randomUUID();
    when(repository.findSnapshot(id)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.detail(PATIENT, false, id))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void listeLesCreneauxPris() {
    AppointmentQueryService service = new AppointmentQueryService(repository, doctors, audit);
    when(repository.findActiveByDoctorBetween(eq(DOCTOR), any(), any()))
        .thenReturn(List.of(snapshot(UUID.randomUUID(), AppointmentStatus.CONFIRMED)));

    BookedSlotsResponse booked = service.bookedSlots(DOCTOR, START, END);

    assertThat(booked.doctorId()).isEqualTo(DOCTOR);
    assertThat(booked.slots()).hasSize(1);
    assertThat(booked.slots().get(0).startAt()).isEqualTo(START);
  }

  @Test
  void agregeLesStatistiquesParJourEtStatut() {
    AppointmentStatsService service = new AppointmentStatsService(repository);
    when(repository.findBetween(any(), any()))
        .thenReturn(
            List.of(
                snapshot(UUID.randomUUID(), AppointmentStatus.CONFIRMED),
                snapshot(UUID.randomUUID(), AppointmentStatus.CONFIRMED),
                snapshot(UUID.randomUUID(), AppointmentStatus.CANCELLED)));

    LocalDate day = LocalDate.of(2027, 1, 15);
    AppointmentStatsResponse stats = service.between(day, day);

    assertThat(stats.from()).isEqualTo(day);
    assertThat(stats.days()).hasSize(1);
    assertThat(stats.days().get(0).counts().get("CONFIRMED")).isEqualTo(2L);
    assertThat(stats.days().get(0).counts().get("CANCELLED")).isEqualTo(1L);
  }
}
