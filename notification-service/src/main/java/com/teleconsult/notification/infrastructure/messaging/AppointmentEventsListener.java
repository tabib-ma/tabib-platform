package com.teleconsult.notification.infrastructure.messaging;

import com.teleconsult.notification.application.command.NotifyParticipantsHandler;
import com.teleconsult.notification.application.command.SendEmailsHandler;
import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.platform.consumer.IdempotentEventHandler;
import com.teleconsult.platform.consumer.ProcessedEventRepository;
import com.teleconsult.platform.events.EventEnvelope;
import java.time.Instant;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Notifie patient et médecin. Contrat : contracts/events/appointment-event.schema.json. */
@Component
public class AppointmentEventsListener
    extends IdempotentEventHandler<AppointmentEventsListener.AppointmentPayload> {

  private static final TypeReference<EventEnvelope<AppointmentPayload>> ENVELOPE =
      new TypeReference<>() {};

  private final NotifyParticipantsHandler notify;
  private final SendEmailsHandler emails;
  private final JsonMapper json;

  public AppointmentEventsListener(
      ProcessedEventRepository processed,
      NotifyParticipantsHandler notify,
      SendEmailsHandler emails,
      JsonMapper json) {
    super(processed);
    this.notify = notify;
    this.emails = emails;
    this.json = json;
  }

  @Transactional
  @KafkaListener(topics = "appointment-events", groupId = "notification-service")
  public void onMessage(String raw) {
    handle(json.readValue(raw, ENVELOPE));
  }

  @Override
  protected void doHandle(EventEnvelope<AppointmentPayload> envelope) {
    AppointmentPayload appointment = envelope.payload();
    var event =
        new AppointmentEventView(
            envelope.eventId(),
            envelope.eventType(),
            appointment.appointmentId(),
            appointment.patientId(),
            appointment.doctorId(),
            appointment.startAt(),
            appointment.status());
    emails.handle(event, notify.handle(event));
  }

  record AppointmentPayload(
      UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, String status) {}
}
