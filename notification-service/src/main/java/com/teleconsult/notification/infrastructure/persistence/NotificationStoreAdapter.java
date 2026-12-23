package com.teleconsult.notification.infrastructure.persistence;

import com.teleconsult.notification.domain.port.NotificationStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance : enregistre la trace d'une notification. */
@Component
class NotificationStoreAdapter implements NotificationStore {

  private final NotificationJpaRepository jpa;

  NotificationStoreAdapter(NotificationJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  @Transactional
  public void record(
      UUID recipientUserId, String type, String subject, String body, String status) {
    NotificationJpaEntity entity = new NotificationJpaEntity();
    entity.setId(UUID.randomUUID());
    entity.setRecipientUserId(recipientUserId);
    entity.setType(type);
    entity.setSubject(subject);
    entity.setBody(body);
    entity.setStatus(status);
    entity.setCreatedAt(Instant.now());
    jpa.save(entity);
  }
}
