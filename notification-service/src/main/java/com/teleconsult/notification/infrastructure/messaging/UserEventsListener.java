package com.teleconsult.notification.infrastructure.messaging;

import com.teleconsult.notification.application.command.NotifyParticipantsHandler;
import com.teleconsult.notification.application.command.RecipientProjectionHandler;
import com.teleconsult.notification.application.command.SendEmailsHandler;
import com.teleconsult.notification.domain.event.UserEventView;
import com.teleconsult.platform.consumer.IdempotentEventHandler;
import com.teleconsult.platform.consumer.ProcessedEventRepository;
import com.teleconsult.platform.events.EventEnvelope;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Annuaire, puis email de bienvenue. Contrat : contracts/events/user-event.schema.json. */
@Component
public class UserEventsListener extends IdempotentEventHandler<UserEventsListener.UserPayload> {

  private static final TypeReference<EventEnvelope<UserPayload>> ENVELOPE =
      new TypeReference<>() {};

  private final RecipientProjectionHandler projection;
  private final NotifyParticipantsHandler notify;
  private final SendEmailsHandler emails;
  private final JsonMapper json;

  public UserEventsListener(
      ProcessedEventRepository processed,
      RecipientProjectionHandler projection,
      NotifyParticipantsHandler notify,
      SendEmailsHandler emails,
      JsonMapper json) {
    super(processed);
    this.projection = projection;
    this.notify = notify;
    this.emails = emails;
    this.json = json;
  }

  @Transactional
  @KafkaListener(topics = "user-events", groupId = "notification-service")
  public void onMessage(String raw) {
    handle(json.readValue(raw, ENVELOPE));
  }

  @Override
  protected void doHandle(EventEnvelope<UserPayload> envelope) {
    UserPayload user = envelope.payload();
    var event =
        new UserEventView(
            envelope.eventId(),
            envelope.eventType(),
            user.userId(),
            user.email(),
            user.displayName(),
            "ACTIVE".equals(user.status()));
    projection.handle(event);
    emails.handle(event, notify.handle(event));
  }

  record UserPayload(UUID userId, String email, String displayName, String status) {}
}
