package com.teleconsult.appointment.application.command;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.exception.IdempotencyKeyReusedException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorAvailabilityPort;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.appointment.domain.port.IdempotencyStore;
import java.time.Instant;
import java.util.Optional;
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
    UUID newId = UUID.randomUUID();
    Optional<UUID> alreadyBooked =
        idempotency.reserve(command.idempotencyKey(), command.patientId(), newId);
    if (alreadyBooked.isPresent()) {
      return replay(command, alreadyBooked.get());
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
            newId, command.patientId(), command.doctorId(), slot, command.reason(), now);
    UUID id = repository.save(appointment).id();
    events.publish(appointment.pullEvents());
    return id;
  }

  /** Même clé : rend le rendez-vous déjà créé, ou refuse si la demande a changé. */
  private UUID replay(BookCommand command, UUID appointmentId) {
    return repository
        .findById(appointmentId)
        .filter(
            booked -> booked.isSameBooking(command.doctorId(), command.startAt(), command.reason()))
        .map(Appointment::id)
        .orElseThrow(IdempotencyKeyReusedException::new);
  }

  private static AppointmentException doctorUnavailable() {
    return new AppointmentException(
        AppointmentErrorCode.DOCTOR_UNAVAILABLE, "Le medecin n'est pas disponible a cet horaire.");
  }
}
