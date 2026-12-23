package com.teleconsult.notification.application.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.notification.domain.port.NotificationSender;
import com.teleconsult.notification.domain.port.NotificationStore;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationHandlerTest {

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();
  private static final UUID APPOINTMENT = UUID.randomUUID();
  private static final Instant START = Instant.parse("2027-01-15T09:30:00Z");

  private final NotificationSender sender = mock(NotificationSender.class);
  private final NotificationStore store = mock(NotificationStore.class);
  private final NotificationHandler handler = new NotificationHandler(sender, store);

  private NotifyCommand command(String eventType) {
    return new NotifyCommand(eventType, APPOINTMENT, PATIENT, DOCTOR, START);
  }

  @Test
  void envoieEtTraceUneNotificationReussie() {
    when(sender.send(any(), any(), any())).thenReturn(true);

    handler.handle(command("AppointmentConfirmed"));

    verify(sender).send(eq(PATIENT), any(), any());
    verify(store).record(eq(PATIENT), eq("AppointmentConfirmed"), any(), any(), eq("SENT"));
  }

  @Test
  void traceUnEchecDEnvoi() {
    when(sender.send(any(), any(), any())).thenReturn(false);

    handler.handle(command("AppointmentCancelled"));

    verify(store).record(eq(PATIENT), eq("AppointmentCancelled"), any(), any(), eq("FAILED"));
  }

  @Test
  void couvreTousLesLibellesDeSujet() {
    when(sender.send(any(), any(), any())).thenReturn(true);

    handler.handle(command("AppointmentConfirmed"));
    handler.handle(command("AppointmentRejected"));
    handler.handle(command("AppointmentCancelled"));
    handler.handle(command("AppointmentReminderDue"));
    handler.handle(command("AutreEvenement"));

    verify(sender, times(5)).send(eq(PATIENT), any(), any());
  }
}
