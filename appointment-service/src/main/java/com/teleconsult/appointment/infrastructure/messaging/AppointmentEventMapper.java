package com.teleconsult.appointment.infrastructure.messaging;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.platform.outbox.EventMapper;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Contrat : contracts/events/appointment-event.schema.json. Jamais de motif. */
@Component
class AppointmentEventMapper implements EventMapper<AppointmentEvent> {

  @Override
  public String topic(AppointmentEvent event) {
    return "appointment-events";
  }

  @Override
  public String eventType(AppointmentEvent event) {
    return event.type();
  }

  @Override
  public String aggregateId(AppointmentEvent event) {
    return event.appointmentId().toString();
  }

  @Override
  public Object payload(AppointmentEvent event) {
    return new AppointmentPayload(
        event.appointmentId(),
        event.patientId(),
        event.doctorId(),
        event.startAt(),
        event.status());
  }

  record AppointmentPayload(
      UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt, String status) {}
}
