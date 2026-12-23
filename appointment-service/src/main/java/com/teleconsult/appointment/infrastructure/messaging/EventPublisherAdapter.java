package com.teleconsult.appointment.infrastructure.messaging;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Adaptateur de publication : journalise les evenements (le transport Kafka viendra ensuite). */
@Component
class EventPublisherAdapter implements DomainEventPublisher {

  private static final Logger LOG = LoggerFactory.getLogger(EventPublisherAdapter.class);

  @Override
  public void publish(List<AppointmentEvent> events) {
    for (AppointmentEvent event : events) {
      LOG.info(
          "Evenement rendez-vous {} pour {}",
          event.getClass().getSimpleName(),
          event.appointmentId());
    }
  }
}
