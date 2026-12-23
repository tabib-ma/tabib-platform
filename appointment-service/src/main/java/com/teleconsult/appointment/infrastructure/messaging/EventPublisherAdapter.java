package com.teleconsult.appointment.infrastructure.messaging;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.platform.events.EventEnvelope;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.common.KafkaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Publie les evenements de rendez-vous sur Kafka ; un broker indisponible n'echoue pas la
 * reservation.
 */
@Component
class EventPublisherAdapter implements DomainEventPublisher {

  private static final Logger LOG = LoggerFactory.getLogger(EventPublisherAdapter.class);
  private static final String TOPIC = "appointment-events";
  private static final String PRODUCER = "appointment-service";
  private static final int VERSION = 1;

  private final KafkaTemplate<String, Object> kafka;

  EventPublisherAdapter(KafkaTemplate<String, Object> kafka) {
    this.kafka = kafka;
  }

  @Override
  public void publish(List<AppointmentEvent> events) {
    for (AppointmentEvent event : events) {
      AppointmentEventPayload payload =
          new AppointmentEventPayload(
              event.appointmentId(),
              event.patientId(),
              event.doctorId(),
              event.startAt(),
              event.status());
      EventEnvelope<AppointmentEventPayload> envelope =
          new EventEnvelope<>(
              UUID.randomUUID(),
              event.type(),
              VERSION,
              event.occurredAt(),
              PRODUCER,
              event.appointmentId().toString(),
              null,
              null,
              payload);
      send(event, envelope);
    }
  }

  private void send(AppointmentEvent event, EventEnvelope<AppointmentEventPayload> envelope) {
    try {
      kafka.send(TOPIC, envelope.aggregateId(), envelope);
    } catch (KafkaException unavailable) {
      LOG.warn(
          "Publication Kafka indisponible pour {} : {}", event.type(), unavailable.getMessage());
    }
  }

  record AppointmentEventPayload(
      UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, String status) {}
}
