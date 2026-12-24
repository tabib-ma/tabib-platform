package com.teleconsult.notification.domain.port;

import com.teleconsult.notification.domain.model.Recipient;

/** Canal d'envoi (Strategy) : SMTP aujourd'hui. */
public interface NotificationSender {

  /**
   * Fait une seule tentative. Un échec lève une NotificationException : EMAIL_UNAVAILABLE s'il est
   * temporaire, EMAIL_REJECTED s'il est définitif.
   */
  void send(Recipient to, String subject, String html);
}
