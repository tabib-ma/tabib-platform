package com.teleconsult.appointment.domain.port;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import java.util.List;

/** Port de publication des evenements du domaine (implemente par l'adaptateur messaging). */
public interface DomainEventPublisher {

  void publish(List<AppointmentEvent> events);
}
