package com.teleconsult.notification.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, UUID> {

  boolean existsByEventIdAndRecipientId(UUID eventId, UUID recipientId);
}
