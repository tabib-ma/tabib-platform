package com.teleconsult.notification.infrastructure.persistence;

import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.model.NotificationStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
class NotificationJpaEntity {

  @Id private UUID id;
  private UUID eventId;
  private UUID recipientId;
  private String template;

  @Enumerated(EnumType.STRING)
  private NotificationStatus status;

  private int attempts;
  private Instant sentAt;
  private String lastError;

  protected NotificationJpaEntity() {}

  NotificationJpaEntity(Notification notification) {
    id = notification.id();
    eventId = notification.eventId();
    recipientId = notification.recipientId();
    template = notification.template().toString();
    status = notification.status();
    attempts = notification.attempts();
    sentAt = notification.sentAt();
    lastError = notification.lastError();
  }
}
