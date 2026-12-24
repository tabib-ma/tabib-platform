package com.teleconsult.notification.infrastructure.persistence;

import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.port.NotificationRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class JpaNotificationAdapter implements NotificationRepository {

  private final NotificationJpaRepository notifications;

  JpaNotificationAdapter(NotificationJpaRepository notifications) {
    this.notifications = notifications;
  }

  @Override
  public boolean existsFor(UUID eventId, UUID recipientId) {
    return notifications.existsByEventIdAndRecipientId(eventId, recipientId);
  }

  /** Écrit tout de suite : la contrainte unique refuse un doublon avant l'envoi de l'email. */
  @Override
  public void save(Notification notification) {
    notifications.saveAndFlush(new NotificationJpaEntity(notification));
  }
}
