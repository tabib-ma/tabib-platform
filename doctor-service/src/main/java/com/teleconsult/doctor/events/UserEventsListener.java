package com.teleconsult.doctor.events;

import com.teleconsult.doctor.profile.command.DoctorMeService;
import com.teleconsult.platform.consumer.IdempotentEventHandler;
import com.teleconsult.platform.consumer.ProcessedEventRepository;
import com.teleconsult.platform.events.EventEnvelope;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consomme les evenements utilisateur (idempotent, transactionnel). Contrat :
 * contracts/events/user-event.schema.json.
 */
@Component
public class UserEventsListener extends IdempotentEventHandler<UserEventsListener.UserPayload> {

  private static final TypeReference<EventEnvelope<UserPayload>> ENVELOPE_TYPE =
      new TypeReference<>() {};

  private final DoctorMeService doctorMeService;
  private final JsonMapper jsonMapper;

  public UserEventsListener(
      ProcessedEventRepository processed, DoctorMeService doctorMeService, JsonMapper jsonMapper) {
    super(processed);
    this.doctorMeService = doctorMeService;
    this.jsonMapper = jsonMapper;
  }

  @Transactional
  @KafkaListener(
      topics = "user-events",
      groupId = "${spring.kafka.consumer.group-id:doctor-service}")
  public void onMessage(String raw) {
    EventEnvelope<UserPayload> envelope = jsonMapper.readValue(raw, ENVELOPE_TYPE);
    handle(envelope);
  }

  @Override
  protected void doHandle(EventEnvelope<UserPayload> envelope) {
    UserPayload payload = envelope.payload();
    if ("USER_REGISTERED".equals(envelope.eventType()) && "DOCTOR".equals(payload.role())) {
      doctorMeService.createPending(payload.userId(), payload.displayName());
    }
  }

  /** Payload de user-event.schema.json. */
  public record UserPayload(
      UUID userId, String email, String displayName, String role, String status) {}
}
