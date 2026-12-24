package com.teleconsult.appointment.application.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AppointmentSchedulerTest {

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2027-01-15T12:00:00Z");
  private static final Instant BOOKED_AT = Instant.parse("2027-01-14T09:00:00Z");

  private final AppointmentRepository repository = mock(AppointmentRepository.class);
  private final DomainEventPublisher events = mock(DomainEventPublisher.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final AppointmentScheduler scheduler =
      new AppointmentScheduler(repository, events, clock, Duration.ofHours(24));

  private static Appointment confirmed(Instant start) {
    Appointment appointment =
        Appointment.book(
            UUID.randomUUID(),
            PATIENT,
            DOCTOR,
            new TimeSlot(start, start.plus(Duration.ofMinutes(30))),
            "motif",
            BOOKED_AT);
    appointment.confirm(DOCTOR, BOOKED_AT);
    return appointment;
  }

  @Test
  void envoieLeRappelUneSeuleFois() {
    Appointment soon = confirmed(NOW.plus(Duration.ofMinutes(30)));
    when(repository.findConfirmedStartingBetween(any(), any())).thenReturn(List.of(soon));

    scheduler.sendDueReminders();

    assertThat(soon.reminderSentAt()).isPresent();
    verify(repository).save(soon);
    verify(events).publish(anyList());
  }

  @Test
  void passeEnNoShowUnRendezVousConfirmeDontLaFenetreEstClose() {
    Appointment past = confirmed(Instant.parse("2027-01-15T10:00:00Z"));
    when(repository.findConfirmedStartingBefore(any())).thenReturn(List.of(past));

    scheduler.markPastConfirmedAsNoShow();

    assertThat(past.status()).isEqualTo(AppointmentStatus.NO_SHOW);
    verify(repository).save(past);
    verify(events).publish(anyList());
  }
}
