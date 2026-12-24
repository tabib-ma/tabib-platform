package com.teleconsult.appointment.application.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.exception.IdempotencyKeyReusedException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.ConsultationWindow;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorAvailabilityPort;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.appointment.domain.port.IdempotencyStore;
import com.teleconsult.appointment.domain.port.VideoRoomPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AppointmentCommandHandlersTest {

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();
  private static final UUID KEY = UUID.randomUUID();
  private static final UUID OTHER = UUID.randomUUID();

  private final AppointmentRepository repository = mock(AppointmentRepository.class);
  private final DoctorAvailabilityPort availability = mock(DoctorAvailabilityPort.class);
  private final DomainEventPublisher events = mock(DomainEventPublisher.class);
  private final IdempotencyStore idempotency = mock(IdempotencyStore.class);
  private final VideoRoomPort videoRoom = mock(VideoRoomPort.class);

  private static TimeSlot futureSlot(Duration ahead) {
    Instant start = Instant.now().plus(ahead);
    return new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
  }

  private static Appointment pending() {
    return Appointment.book(
        UUID.randomUUID(),
        PATIENT,
        DOCTOR,
        futureSlot(Duration.ofHours(2)),
        "motif",
        Instant.now());
  }

  private static Appointment confirmedSoon() {
    Instant start = Instant.now().plus(Duration.ofMinutes(5));
    TimeSlot slot = new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
    Appointment appointment =
        Appointment.book(UUID.randomUUID(), PATIENT, DOCTOR, slot, "motif", Instant.now());
    appointment.confirm(DOCTOR, Instant.now());
    return appointment;
  }

  @Test
  void reserveUnRendezVous() {
    BookAppointmentHandler handler =
        new BookAppointmentHandler(repository, availability, events, idempotency);
    Instant start = Instant.now().plus(Duration.ofHours(3));
    TimeSlot slot = new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
    when(availability.bookableSlot(DOCTOR, start)).thenReturn(Optional.of(slot));
    when(repository.existsActiveForDoctor(eq(DOCTOR), any())).thenReturn(false);
    when(repository.existsActiveForPatient(eq(PATIENT), any())).thenReturn(false);
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    UUID id = handler.handle(new BookCommand(PATIENT, DOCTOR, start, "motif", KEY));

    assertThat(id).isNotNull();
    verify(events).publish(anyList());
  }

  @Test
  void leRejeuRendLeRendezVousDejaCree() {
    BookAppointmentHandler handler =
        new BookAppointmentHandler(repository, availability, events, idempotency);
    Instant start = Instant.now().plus(Duration.ofHours(3));
    TimeSlot slot = new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
    Appointment existing =
        Appointment.book(UUID.randomUUID(), PATIENT, DOCTOR, slot, "motif", Instant.now());
    when(idempotency.reserve(eq(KEY), eq(PATIENT), any())).thenReturn(Optional.of(existing.id()));
    when(repository.findById(existing.id())).thenReturn(Optional.of(existing));

    assertThat(handler.handle(new BookCommand(PATIENT, DOCTOR, start, " motif ", KEY)))
        .isEqualTo(existing.id());
    assertThatThrownBy(() -> handler.handle(new BookCommand(PATIENT, DOCTOR, start, "autre", KEY)))
        .isInstanceOf(IdempotencyKeyReusedException.class);
    verify(availability, never()).bookableSlot(any(), any());
    verify(repository, never()).save(any());
    verify(events, never()).publish(anyList());
  }

  @Test
  void refuseQuandLeMedecinEstIndisponible() {
    BookAppointmentHandler handler =
        new BookAppointmentHandler(repository, availability, events, idempotency);
    Instant start = Instant.now().plus(Duration.ofHours(3));
    when(availability.bookableSlot(any(), any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> handler.handle(new BookCommand(PATIENT, DOCTOR, start, null, KEY)))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void refuseQuandLeCreneauEstPris() {
    BookAppointmentHandler handler =
        new BookAppointmentHandler(repository, availability, events, idempotency);
    Instant start = Instant.now().plus(Duration.ofHours(3));
    TimeSlot slot = new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
    when(availability.bookableSlot(DOCTOR, start)).thenReturn(Optional.of(slot));
    when(repository.existsActiveForDoctor(eq(DOCTOR), any())).thenReturn(true);

    assertThatThrownBy(() -> handler.handle(new BookCommand(PATIENT, DOCTOR, start, null, KEY)))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void refuseQuandLePatientAUnConflit() {
    BookAppointmentHandler handler =
        new BookAppointmentHandler(repository, availability, events, idempotency);
    Instant start = Instant.now().plus(Duration.ofHours(3));
    TimeSlot slot = new TimeSlot(start, start.plus(Duration.ofMinutes(30)));
    when(availability.bookableSlot(DOCTOR, start)).thenReturn(Optional.of(slot));
    when(repository.existsActiveForDoctor(eq(DOCTOR), any())).thenReturn(false);
    when(repository.existsActiveForPatient(eq(PATIENT), any())).thenReturn(true);

    assertThatThrownBy(() -> handler.handle(new BookCommand(PATIENT, DOCTOR, start, null, KEY)))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void confirmeRefuseEtAnnule() {
    AppointmentDecisionHandler handler = new AppointmentDecisionHandler(repository, events);
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    Appointment toConfirm = pending();
    when(repository.findById(toConfirm.id())).thenReturn(Optional.of(toConfirm));
    handler.confirm(DOCTOR, toConfirm.id());
    assertThat(toConfirm.status()).isEqualTo(AppointmentStatus.CONFIRMED);

    Appointment toReject = pending();
    when(repository.findById(toReject.id())).thenReturn(Optional.of(toReject));
    handler.reject(DOCTOR, toReject.id(), "indisponible");
    assertThat(toReject.status()).isEqualTo(AppointmentStatus.REJECTED);

    Appointment toCancel = pending();
    when(repository.findById(toCancel.id())).thenReturn(Optional.of(toCancel));
    handler.cancel(PATIENT, toCancel.id(), "empeche");
    assertThat(toCancel.status()).isEqualTo(AppointmentStatus.CANCELLED);
  }

  @Test
  void decisionSurRendezVousIntrouvable() {
    AppointmentDecisionHandler handler = new AppointmentDecisionHandler(repository, events);
    UUID missing = UUID.randomUUID();
    when(repository.findById(missing)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> handler.confirm(DOCTOR, missing))
        .isInstanceOf(AppointmentException.class);
  }

  @Test
  void demarreTermineEtRejointLaTeleconsultation() {
    ConsultationHandler handler = new ConsultationHandler(repository, events, videoRoom);
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    Appointment started = confirmedSoon();
    when(repository.findById(started.id())).thenReturn(Optional.of(started));
    handler.start(DOCTOR, started.id());
    assertThat(started.status()).isEqualTo(AppointmentStatus.IN_PROGRESS);

    when(videoRoom.roomUrl(any())).thenReturn("https://meet.jit.si/salle");
    ConsultationJoinResponse join = handler.join(PATIENT, started.id());
    assertThat(join.roomUrl()).isEqualTo("https://meet.jit.si/salle");
    assertThat(join.availableUntil()).isNotNull();

    handler.complete(DOCTOR, started.id());
    assertThat(started.status()).isEqualTo(AppointmentStatus.COMPLETED);
  }

  @Test
  void refuseLAccesSalleAUnNonParticipant() {
    ConsultationHandler handler = new ConsultationHandler(repository, events, videoRoom);
    Appointment started = confirmedSoon();
    started.startConsultation(DOCTOR, "salle", ConsultationWindow.standard(), Instant.now());
    when(repository.findById(started.id())).thenReturn(Optional.of(started));

    assertThatThrownBy(() -> handler.join(OTHER, started.id()))
        .isInstanceOf(AppointmentException.class);
  }
}
