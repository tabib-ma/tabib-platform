package com.teleconsult.notification.infrastructure.mail;

import com.teleconsult.notification.domain.port.NotificationSender;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Envoi par journalisation (l'integration SMTP viendra ensuite) ; jamais le corps dans le log. */
@Component
class LoggingMailSenderAdapter implements NotificationSender {

  private static final Logger LOG = LoggerFactory.getLogger(LoggingMailSenderAdapter.class);

  @Override
  public boolean send(UUID recipientUserId, String subject, String body) {
    LOG.info("Notification pour {} : {}", recipientUserId, subject);
    return true;
  }
}
