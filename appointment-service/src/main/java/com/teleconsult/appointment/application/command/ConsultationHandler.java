package com.teleconsult.appointment.application.command;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.model.Consultation;
import com.teleconsult.appointment.domain.model.ConsultationWindow;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import com.teleconsult.appointment.domain.port.VideoRoomPort;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Teleconsultation : le medecin demarre et termine, un participant recupere l'acces a la salle. */
@Service
public class ConsultationHandler {

  private static final ConsultationWindow WINDOW = ConsultationWindow.standard();

  private final AppointmentRepository repository;
  private final DomainEventPublisher events;
  private final VideoRoomPort videoRoom;

  public ConsultationHandler(
      AppointmentRepository repository, DomainEventPublisher events, VideoRoomPort videoRoom) {
    this.repository = repository;
    this.events = events;
    this.videoRoom = videoRoom;
  }

  @Transactional
  public void start(UUID actorId, UUID appointmentId) {
    Appointment appointment = load(appointmentId);
    appointment.startConsultation(actorId, UUID.randomUUID().toString(), WINDOW, Instant.now());
    repository.save(appointment);
    events.publish(appointment.pullEvents());
  }

  @Transactional
  public void complete(UUID actorId, UUID appointmentId) {
    Appointment appointment = load(appointmentId);
    appointment.complete(actorId, Instant.now());
    repository.save(appointment);
    events.publish(appointment.pullEvents());
  }

  @Transactional(readOnly = true)
  public ConsultationJoinResponse join(UUID actorId, UUID appointmentId) {
    Appointment appointment = load(appointmentId);
    if (!appointment.isParticipant(actorId)) {
      throw new AppointmentException(
          AppointmentErrorCode.FORBIDDEN, "Acces interdit a ce rendez-vous.");
    }
    if (appointment.status() != AppointmentStatus.IN_PROGRESS) {
      throw notStarted();
    }
    Consultation consultation =
        appointment.consultation().orElseThrow(ConsultationHandler::notStarted);
    String url = videoRoom.roomUrl(consultation.roomName());
    return new ConsultationJoinResponse(url, WINDOW.closesAt(appointment.slot()));
  }

  private Appointment load(UUID appointmentId) {
    return repository.findById(appointmentId).orElseThrow(ConsultationHandler::notFound);
  }

  private static AppointmentException notFound() {
    return new AppointmentException(AppointmentErrorCode.NOT_FOUND, "Rendez-vous introuvable.");
  }

  private static AppointmentException notStarted() {
    return new AppointmentException(
        AppointmentErrorCode.OUTSIDE_CONSULTATION_WINDOW,
        "La téléconsultation n'est pas en cours.");
  }
}
