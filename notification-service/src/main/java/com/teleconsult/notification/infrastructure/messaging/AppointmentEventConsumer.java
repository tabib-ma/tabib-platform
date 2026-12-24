package com.teleconsult.notification.infrastructure.messaging;

import com.teleconsult.notification.application.command.NotificationHandler;
import com.teleconsult.notification.application.command.NotifyCommand;
import java.time.Instant;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Ecoute les evenements de rendez-vous et declenche la notification correspondante. */
@Component
class AppointmentEventConsumer {

  private final NotificationHandler handler;

  AppointmentEventConsumer(NotificationHandler handler) {
    this.handler = handler;
  }

  @KafkaListener(
      topics = "${tabib.topics.appointment-events:appointment-events}",
      groupId = "notification-service")
  void onEvent(EventMessage message) {
    EventPayload payload = message.payload();
    if (payload != null) {
      handler.handle(
          new NotifyCommand(
              message.eventType(),
              payload.appointmentId(),
              payload.patientId(),
              payload.doctorId(),
              payload.startAt()));
    }
  }

  record EventMessage(String eventType, EventPayload payload) {}

  record EventPayload(UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt) {}
}
