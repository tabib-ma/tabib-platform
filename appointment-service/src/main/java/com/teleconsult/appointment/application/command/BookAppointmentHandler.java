package com.teleconsult.appointment.application.command;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorAvailabilityPort;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.appointment.domain.port.IdempotencyStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reserve un rendez-vous : disponibilite du medecin, absence de conflit, puis creation PENDING. */
@Service
public class BookAppointmentHandler {

  private final AppointmentRepository repository;
  private final DoctorAvailabilityPort availability;
  private final DomainEventPublisher events;
  private final IdempotencyStore idempotency;

  public BookAppointmentHandler(
      AppointmentRepository repository,
      DoctorAvailabilityPort availability,
      DomainEventPublisher events,
      IdempotencyStore idempotency) {
    this.repository = repository;
    this.availability = availability;
    this.events = events;
    this.idempotency = idempotency;
  }

  @Transactional
  public UUID handle(BookCommand command) {
    if (command.idempotencyKey() != null
        && !idempotency.reserveNew(command.idempotencyKey(), command.patientId())) {
      throw new AppointmentException(
          AppointmentErrorCode.IDEMPOTENCY_REPLAY, "Cette demande a deja ete traitee.");
    }
    Instant now = Instant.now();
    TimeSlot slot =
        availability
            .bookableSlot(command.doctorId(), command.startAt())
            .orElseThrow(BookAppointmentHandler::doctorUnavailable);
    if (repository.existsActiveForDoctor(command.doctorId(), slot)) {
      throw new AppointmentException(AppointmentErrorCode.SLOT_TAKEN, "Ce creneau est deja pris.");
    }
    if (repository.existsActiveForPatient(command.patientId(), slot)) {
      throw new AppointmentException(
          AppointmentErrorCode.PATIENT_OVERLAP, "Vous avez deja un rendez-vous a cet horaire.");
    }
    Appointment appointment =
        Appointment.book(
            UUID.randomUUID(),
            command.patientId(),
            command.doctorId(),
            slot,
            command.reason(),
            now);
    UUID id = repository.save(appointment).id();
    events.publish(appointment.pullEvents());
    return id;
  }

  private static AppointmentException doctorUnavailable() {
    return new AppointmentException(
        AppointmentErrorCode.DOCTOR_UNAVAILABLE, "Le medecin n'est pas disponible a cet horaire.");
  }
}
