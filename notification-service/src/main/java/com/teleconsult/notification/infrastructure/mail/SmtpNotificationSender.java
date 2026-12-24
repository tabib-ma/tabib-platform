package com.teleconsult.notification.infrastructure.mail;

import com.teleconsult.notification.application.command.EmailSettings;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.port.NotificationSender;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import java.util.Arrays;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** Envoi SMTP. L'erreur d'origine n'est jamais transmise : elle peut contenir l'adresse. */
@Component
class SmtpNotificationSender implements NotificationSender {

  private final JavaMailSender mail;
  private final EmailSettings settings;

  SmtpNotificationSender(JavaMailSender mail, EmailSettings settings) {
    this.mail = mail;
    this.settings = settings;
  }

  @Override
  public void send(Recipient to, String subject, String html) {
    try {
      var message = new MimeMessageHelper(mail.createMimeMessage(), "UTF-8");
      message.setFrom(settings.from());
      message.setTo(to.email());
      message.setSubject(subject);
      message.setText(html, true);
      mail.send(message.getMimeMessage());
    } catch (MailSendException e) {
      throw isPermanent(e) ? rejected() : unavailable();
    } catch (MailException | MessagingException e) {
      throw rejected();
    }
  }

  /** Adresse refusée par un code 5xx : définitif. Tout autre échec d'envoi est réessayé. */
  private static boolean isPermanent(MailSendException failure) {
    return Arrays.stream(failure.getMessageExceptions())
        .anyMatch(cause ->
            cause instanceof SendFailedException refused
                && refused.getInvalidAddresses() != null
                && refused.getInvalidAddresses().length > 0);
  }

  private static NotificationException rejected() {
    return new NotificationException(NotificationErrorCode.EMAIL_REJECTED, "Email refusé");
  }

  private static NotificationException unavailable() {
    return new NotificationException(
        NotificationErrorCode.EMAIL_UNAVAILABLE, "Serveur SMTP indisponible");
  }
}
