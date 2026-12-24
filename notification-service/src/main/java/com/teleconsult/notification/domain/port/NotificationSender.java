package com.teleconsult.notification.domain.port;

import java.util.UUID;

/** Port d'envoi d'une notification a un destinataire ; renvoie vrai si l'envoi a reussi. */
public interface NotificationSender {

  boolean send(UUID recipientUserId, String subject, String body);
}
