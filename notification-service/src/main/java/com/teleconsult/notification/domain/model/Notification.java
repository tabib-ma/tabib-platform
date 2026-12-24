package com.teleconsult.notification.domain.model;

import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import java.time.Instant;
import java.util.UUID;

/** Email dû à un destinataire pour un événement ; aucun contenu n'est conservé. */
public final class Notification {

  private final UUID id = UUID.randomUUID();
  private final UUID eventId;
  private final UUID recipientId;
  private final TemplateName template;
  private NotificationStatus status = NotificationStatus.PENDING;
  private int attempts;
  private Instant sentAt;
  private String lastError;

  private Notification(UUID eventId, UUID recipientId, TemplateName template) {
    this.eventId = eventId;
    this.recipientId = recipientId;
    this.template = template;
  }

  public static Notification pending(UUID eventId, UUID recipientId, TemplateName template) {
    return new Notification(eventId, recipientId, template);
  }

  public void recordAttempt() {
    attempts++;
  }

  public void markSent(Instant at) {
    finish(NotificationStatus.SENT);
    sentAt = at;
  }

  /** Reçoit un code d'erreur, jamais le message SMTP : il peut contenir l'adresse. */
  public void markFailed(String error) {
    finish(NotificationStatus.FAILED);
    lastError = error;
  }

  private void finish(NotificationStatus target) {
    if (status != NotificationStatus.PENDING) {
      throw new NotificationException(
          NotificationErrorCode.ILLEGAL_TRANSITION, "Notification déjà terminée : " + status);
    }
    status = target;
  }

  public UUID id() {
    return id;
  }

  public UUID eventId() {
    return eventId;
  }

  public UUID recipientId() {
    return recipientId;
  }

  public TemplateName template() {
    return template;
  }

  public NotificationStatus status() {
    return status;
  }

  public int attempts() {
    return attempts;
  }

  public Instant sentAt() {
    return sentAt;
  }

  public String lastError() {
    return lastError;
  }
}
