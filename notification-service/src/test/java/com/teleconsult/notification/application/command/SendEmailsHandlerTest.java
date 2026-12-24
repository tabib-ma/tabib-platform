package com.teleconsult.notification.application.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.model.NotificationStatus;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.model.RenderedEmail;
import com.teleconsult.notification.domain.model.TemplateName;
import com.teleconsult.notification.domain.port.NotificationRepository;
import com.teleconsult.notification.domain.port.NotificationSender;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import com.teleconsult.notification.domain.port.TemplateRenderer;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Envoi, réessais et statut final d'une notification. */
class SendEmailsHandlerTest {

  private static final Recipient PATIENT = recipient("patient@example.ma");
  private static final Recipient DOCTOR = recipient("medecin@example.ma");
  private static final AppointmentEventView EVENT =
      new AppointmentEventView(
          UUID.randomUUID(),
          "APPOINTMENT_CREATED",
          UUID.randomUUID(),
          PATIENT.userId(),
          DOCTOR.userId(),
          Instant.parse("2027-01-15T09:30:00Z"),
          "PENDING");

  private final RecipientDirectory directory = mock();
  private final TemplateRenderer renderer = mock();
  private final NotificationSender sender = mock();
  private final NotificationRepository store = mock();
  private final SendEmailsHandler handler =
      new SendEmailsHandler(
          directory,
          renderer,
          sender,
          store,
          new EmailSettings(
              "https://tabib.ma", "Africa/Casablanca", "x@tabib.ma", Duration.ofMillis(1)));
  private final Notification toPatient = pending(PATIENT);
  private final Notification toDoctor = pending(DOCTOR);

  @BeforeEach
  void setUp() {
    when(directory.find(PATIENT.userId())).thenReturn(Optional.of(PATIENT));
    when(directory.find(DOCTOR.userId())).thenReturn(Optional.of(DOCTOR));
    when(renderer.render(any())).thenReturn(new RenderedEmail("Sujet", "<p>Corps</p>"));
  }

  @Test
  void reessaieUnEchecTemporairePuisMarqueEnvoye() {
    NotificationException busy = failure(NotificationErrorCode.EMAIL_UNAVAILABLE);
    doThrow(busy).doThrow(busy).doNothing().when(sender).send(eq(PATIENT), any(), any());

    handler.handle(EVENT, List.of(toPatient));

    assertOutcome(toPatient, NotificationStatus.SENT, 3, null);
    assertThat(toPatient.sentAt()).isNotNull();
    verify(store).save(toPatient);
  }

  @Test
  void abandonneApresTroisEchecsSansPriverLAutreDestinataire() {
    doThrow(failure(NotificationErrorCode.EMAIL_UNAVAILABLE))
        .when(sender)
        .send(eq(PATIENT), any(), any());
    doNothing().when(sender).send(eq(DOCTOR), any(), any());

    handler.handle(EVENT, List.of(toPatient, toDoctor));

    assertOutcome(toPatient, NotificationStatus.FAILED, 3, "NOTIF_EMAIL_UNAVAILABLE");
    assertOutcome(toDoctor, NotificationStatus.SENT, 1, null);
  }

  @Test
  void neReessaiePasUnRefusDefinitif() {
    doThrow(failure(NotificationErrorCode.EMAIL_REJECTED)).when(sender).send(any(), any(), any());

    handler.handle(EVENT, List.of(toPatient));

    assertOutcome(toPatient, NotificationStatus.FAILED, 1, "NOTIF_EMAIL_REJECTED");
  }

  @Test
  void nEnvoieRienSiUnRenduEchoue() {
    when(renderer.render(any()))
        .thenReturn(new RenderedEmail("Sujet", ""))
        .thenThrow(new IllegalStateException("modèle illisible"));

    assertThatThrownBy(() -> handler.handle(EVENT, List.of(toPatient, toDoctor)))
        .isInstanceOf(IllegalStateException.class);
    verifyNoInteractions(sender);
  }

  /** Arrêt du service pendant l'attente : la transaction s'annule, l'événement sera relu. */
  @Test
  void neConclutPasAUnEchecSiLeServiceSArrete() {
    doThrow(failure(NotificationErrorCode.EMAIL_UNAVAILABLE))
        .when(sender)
        .send(any(), any(), any());
    Thread.currentThread().interrupt();
    try {
      assertThatThrownBy(() -> handler.handle(EVENT, List.of(toPatient)))
          .isNotInstanceOf(NotificationException.class);
    } finally {
      Thread.interrupted();
    }
    assertThat(toPatient.status()).isEqualTo(NotificationStatus.PENDING);
  }

  private static void assertOutcome(
      Notification notification, NotificationStatus status, int attempts, String error) {
    assertThat(notification.status()).isEqualTo(status);
    assertThat(notification.attempts()).isEqualTo(attempts);
    assertThat(notification.lastError()).isEqualTo(error);
  }

  private static NotificationException failure(NotificationErrorCode code) {
    return new NotificationException(code, "échec simulé");
  }

  private static Notification pending(Recipient to) {
    return Notification.pending(EVENT.eventId(), to.userId(), TemplateName.APPOINTMENT_REQUESTED);
  }

  private static Recipient recipient(String email) {
    return new Recipient(UUID.randomUUID(), "Nom", email, true);
  }
}
