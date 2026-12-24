package com.teleconsult.notification.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.event.RecipientRole;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Cycle de vie d'une notification et choix du destinataire d'un rendez-vous. */
class NotificationTest {

  private static final UUID EVENT = UUID.randomUUID();
  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2027-01-15T09:30:00Z");

  @Test
  void commenceEnAttenteSansTentative() {
    Notification notification = pending();

    assertThat(notification.id()).isNotNull();
    assertThat(notification.eventId()).isEqualTo(EVENT);
    assertThat(notification.recipientId()).isEqualTo(PATIENT);
    assertThat(notification.template()).isEqualTo(TemplateName.WELCOME);
    assertThat(notification.status()).isEqualTo(NotificationStatus.PENDING);
    assertThat(notification.attempts()).isZero();
  }

  @Test
  void passeAEnvoyeeAvecSaDate() {
    Notification notification = pending();
    notification.recordAttempt();
    notification.markSent(NOW);

    assertThat(notification.status()).isEqualTo(NotificationStatus.SENT);
    assertThat(notification.attempts()).isEqualTo(1);
    assertThat(notification.sentAt()).isEqualTo(NOW);
    assertThat(notification.lastError()).isNull();
  }

  @Test
  void uneNotificationEnEchecNeChangePlus() {
    Notification notification = pending();
    notification.markFailed("SMTP_REFUSED");

    assertThatThrownBy(() -> notification.markSent(NOW))
        .isInstanceOfSatisfying(
            NotificationException.class,
            e -> assertThat(e.errorCode()).isEqualTo(NotificationErrorCode.ILLEGAL_TRANSITION));
    assertThat(notification.status()).isEqualTo(NotificationStatus.FAILED);
    assertThat(notification.lastError()).isEqualTo("SMTP_REFUSED");
    assertThat(notification.sentAt()).isNull();
  }

  @Test
  void designeLeParticipantSelonSonRole() {
    AppointmentEventView event =
        new AppointmentEventView(
            EVENT, "APPOINTMENT_CREATED", UUID.randomUUID(), PATIENT, DOCTOR, NOW, "PENDING");

    assertThat(event.participant(RecipientRole.PATIENT)).isEqualTo(PATIENT);
    assertThat(event.participant(RecipientRole.DOCTOR)).isEqualTo(DOCTOR);
    assertThatIllegalArgumentException().isThrownBy(() -> event.participant(RecipientRole.USER));
  }

  private static Notification pending() {
    return Notification.pending(EVENT, PATIENT, TemplateName.WELCOME);
  }
}
