package com.teleconsult.notification.application.command;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.event.UserEventView;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.port.NotificationRepository;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Crée une notification par (eventId, destinataire), selon {@link TemplateFactory}. */
@Service
public class NotifyParticipantsHandler {

  private final TemplateFactory templates;
  private final RecipientDirectory directory;
  private final NotificationRepository notifications;

  public NotifyParticipantsHandler(
      TemplateFactory templates,
      RecipientDirectory directory,
      NotificationRepository notifications) {
    this.templates = templates;
    this.directory = directory;
    this.notifications = notifications;
  }

  public void handle(UserEventView event) {
    templates
        .planFor(event.eventType())
        .ifPresent(plan -> notify(event.eventId(), plan, List.of(find(event.userId()))));
  }

  public void handle(AppointmentEventView event) {
    templates
        .planFor(event.eventType())
        .ifPresent(plan -> {
          // Tous les destinataires sont résolus avant la première notification.
          List<Recipient> targets =
              plan.recipients().stream().map(event::participant).map(this::find).toList();
          notify(event.eventId(), plan, targets);
        });
  }

  private void notify(UUID eventId, NotificationPlan plan, List<Recipient> targets) {
    for (Recipient to : targets) {
      if (!notifications.existsFor(eventId, to.userId())) {
        notifications.save(Notification.pending(eventId, to.userId(), plan.template()));
      }
    }
  }

  private Recipient find(UUID userId) {
    return directory
        .find(userId)
        .orElseThrow(() ->
            new NotificationException(
                NotificationErrorCode.RECIPIENT_NOT_FOUND, "Destinataire inconnu : " + userId));
  }
}
