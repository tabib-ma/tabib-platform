package com.teleconsult.appointment.application.command;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.CancellationPolicy;
import com.teleconsult.appointment.domain.model.NoticePeriodCancellationPolicy;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Decisions sur un rendez-vous existant : confirmation, refus, annulation. */
@Service
public class AppointmentDecisionHandler {

  private final AppointmentRepository repository;
  private final DomainEventPublisher events;
  private final CancellationPolicy cancellationPolicy =
      NoticePeriodCancellationPolicy.twoHoursBefore();

  public AppointmentDecisionHandler(AppointmentRepository repository, DomainEventPublisher events) {
    this.repository = repository;
    this.events = events;
  }

  @Transactional
  public void confirm(UUID actorId, UUID appointmentId) {
    Appointment appointment = load(appointmentId);
    appointment.confirm(actorId, Instant.now());
    persist(appointment);
  }

  @Transactional
  public void reject(UUID actorId, UUID appointmentId, String reason) {
    Appointment appointment = load(appointmentId);
    appointment.reject(actorId, reason, Instant.now());
    persist(appointment);
  }

  @Transactional
  public void cancel(UUID actorId, UUID appointmentId, String reason) {
    Appointment appointment = load(appointmentId);
    appointment.cancel(actorId, reason, cancellationPolicy, Instant.now());
    persist(appointment);
  }

  private Appointment load(UUID appointmentId) {
    return repository.findById(appointmentId).orElseThrow(AppointmentDecisionHandler::notFound);
  }

  private void persist(Appointment appointment) {
    repository.save(appointment);
    events.publish(appointment.pullEvents());
  }

  private static AppointmentException notFound() {
    return new AppointmentException(AppointmentErrorCode.NOT_FOUND, "Rendez-vous introuvable.");
  }
}
