package com.teleconsult.notification.domain.port;

import java.util.UUID;

/** Port de journalisation des notifications envoyees (trace, statut). */
public interface NotificationStore {

  void record(UUID recipientUserId, String type, String subject, String body, String status);
}
