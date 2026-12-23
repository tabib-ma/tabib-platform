package com.teleconsult.notification.application.command;

import com.teleconsult.notification.domain.port.NotificationSender;
import com.teleconsult.notification.domain.port.NotificationStore;
import org.springframework.stereotype.Service;

/** Transforme un evenement de rendez-vous en notification, l'envoie et en garde la trace. */
@Service
public class NotificationHandler {

  private final NotificationSender sender;
  private final NotificationStore store;

  public NotificationHandler(NotificationSender sender, NotificationStore store) {
    this.sender = sender;
    this.store = store;
  }

  public void handle(NotifyCommand command) {
    String subject = subjectFor(command.eventType());
    String body = bodyFor(command);
    boolean sent = sender.send(command.patientId(), subject, body);
    store.record(command.patientId(), command.eventType(), subject, body, sent ? "SENT" : "FAILED");
  }

  private static String subjectFor(String eventType) {
    return switch (eventType) {
      case "AppointmentConfirmed" -> "Votre rendez-vous est confirme";
      case "AppointmentRejected" -> "Votre rendez-vous a ete refuse";
      case "AppointmentCancelled" -> "Votre rendez-vous a ete annule";
      case "AppointmentReminderDue" -> "Rappel de votre rendez-vous";
      default -> "Mise a jour de votre rendez-vous";
    };
  }

  private static String bodyFor(NotifyCommand command) {
    return "Rendez-vous " + command.appointmentId() + " prevu le " + command.startAt() + ".";
  }
}
