package com.teleconsult.notification.application.command;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.event.UserEventView;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.notification.domain.model.EmailContext;
import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.model.RenderedEmail;
import com.teleconsult.notification.domain.port.NotificationRepository;
import com.teleconsult.notification.domain.port.NotificationSender;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import com.teleconsult.notification.domain.port.TemplateRenderer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Service;

/** Envoie les notifications en attente : 3 tentatives au plus, puis SENT ou FAILED. */
@Service
public class SendEmailsHandler {

  private static final Logger LOG = LoggerFactory.getLogger(SendEmailsHandler.class);
  private static final int MAX_RETRIES = 2;

  private final RecipientDirectory directory;
  private final TemplateRenderer renderer;
  private final NotificationSender sender;
  private final NotificationRepository notifications;
  private final EmailSettings settings;
  private final RetryTemplate retry;

  public SendEmailsHandler(
      RecipientDirectory directory,
      TemplateRenderer renderer,
      NotificationSender sender,
      NotificationRepository notifications,
      EmailSettings settings) {
    this.directory = directory;
    this.renderer = renderer;
    this.sender = sender;
    this.notifications = notifications;
    this.settings = settings;
    this.retry =
        new RetryTemplate(
            RetryPolicy.builder()
                .maxRetries(MAX_RETRIES)
                .delay(settings.retryDelay())
                .multiplier(2)
                .predicate(SendEmailsHandler::isTemporary)
                .build());
  }

  public void handle(UserEventView event, List<Notification> pending) {
    sendAll(pending, (notification, to) -> EmailContext.welcome(to, settings.appUrl()));
  }

  public void handle(AppointmentEventView event, List<Notification> pending) {
    sendAll(
        pending,
        (notification, to) ->
            EmailContext.appointment(
                notification.template(),
                to,
                event,
                find(event.doctorId()).displayName(),
                settings.timezone(),
                settings.appUrl()));
  }

  private void sendAll(
      List<Notification> pending, BiFunction<Notification, Recipient, EmailContext> contexts) {
    // Tout est rendu avant le premier envoi : un modèle en erreur ne laisse aucun email parti.
    List<Delivery> deliveries =
        pending.stream()
            .map(notification -> {
              Recipient to = find(notification.recipientId());
              return new Delivery(
                  notification, to, renderer.render(contexts.apply(notification, to)));
            })
            .toList();
    deliveries.forEach(this::send);
  }

  private void send(Delivery delivery) {
    Notification notification = delivery.notification();
    RenderedEmail email = delivery.email();
    try {
      retry.invoke(() -> {
        notification.recordAttempt();
        sender.send(delivery.to(), email.subject(), email.html());
      });
      notification.markSent(Instant.now());
    } catch (NotificationException e) {
      if (Thread.currentThread().isInterrupted()) {
        // Arrêt du service : la transaction s'annule et l'événement sera relu.
        throw new IllegalStateException("Envoi interrompu", e);
      }
      notification.markFailed(e.errorCode().code());
      LOG.warn(
          "Email abandonné : notification={} code={} tentatives={}",
          notification.id(),
          notification.lastError(),
          notification.attempts());
    }
    notifications.save(notification);
  }

  private static boolean isTemporary(Throwable failure) {
    return failure instanceof NotificationException e
        && e.errorCode() == NotificationErrorCode.EMAIL_UNAVAILABLE;
  }

  private Recipient find(UUID userId) {
    return directory
        .find(userId)
        .orElseThrow(() ->
            new NotificationException(
                NotificationErrorCode.RECIPIENT_NOT_FOUND, "Destinataire inconnu : " + userId));
  }

  private record Delivery(Notification notification, Recipient to, RenderedEmail email) {}
}
