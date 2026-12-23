package com.teleconsult.appointment.infrastructure.messaging;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import java.util.List;
import org.springframework.stereotype.Component;

/** Écrit les événements dans l'outbox, dans la transaction du rendez-vous (ADR-08). */
@Component
class EventPublisherAdapter implements DomainEventPublisher {

  private final OutboxEventPublisher outbox;
  private final AppointmentEventMapper mapper;

  EventPublisherAdapter(OutboxEventPublisher outbox, AppointmentEventMapper mapper) {
    this.outbox = outbox;
    this.mapper = mapper;
  }

  @Override
  public void publish(List<AppointmentEvent> events) {
    events.forEach(event -> outbox.publish(mapper, event));
  }
}
