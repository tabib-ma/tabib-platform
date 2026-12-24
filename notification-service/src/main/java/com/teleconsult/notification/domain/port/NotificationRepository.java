package com.teleconsult.notification.domain.port;

import com.teleconsult.notification.domain.model.Notification;
import java.util.UUID;

/** Trace des notifications, une par (eventId, destinataire). */
public interface NotificationRepository {

  boolean existsFor(UUID eventId, UUID recipientId);

  void save(Notification notification);
}
