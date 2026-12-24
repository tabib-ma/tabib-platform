package com.teleconsult.appointment.application.scheduler;

import com.teleconsult.appointment.domain.model.Appointment;
import com.teleconsult.appointment.domain.model.ConsultationWindow;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DomainEventPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Taches periodiques des rendez-vous : rappels des rendez-vous confirmes a venir et passage
 * automatique en NO_SHOW des rendez-vous confirmes dont la fenetre de consultation est close sans
 * demarrage. La regle metier reste dans l'agregat (markReminderDue, markNoShow) ; le scheduler ne
 * fait que selectionner, declencher et publier.
 */
@Component
public class AppointmentScheduler {

  private final AppointmentRepository repository;
  private final DomainEventPublisher events;
  private final Clock clock;
  private final Duration reminderLeadTime;
  private final ConsultationWindow window = ConsultationWindow.standard();

  public AppointmentScheduler(
      AppointmentRepository repository,
      DomainEventPublisher events,
      Clock clock,
      @Value("${tabib.appointment.reminder-lead-time:PT24H}") Duration reminderLeadTime) {
    this.repository = repository;
    this.events = events;
    this.clock = clock;
    this.reminderLeadTime = reminderLeadTime;
  }

  /** Envoie le rappel des rendez-vous confirmes qui debutent dans la fenetre d'anticipation. */
  @Scheduled(
      fixedDelayString = "${tabib.appointment.reminder-scan-ms:300000}",
      initialDelayString = "${tabib.appointment.scan-initial-delay-ms:60000}")
  @Transactional
  public void sendDueReminders() {
    Instant now = clock.instant();
    for (Appointment appointment :
        repository.findConfirmedStartingBetween(now, now.plus(reminderLeadTime))) {
      if (appointment.markReminderDue(now)) {
        repository.save(appointment);
        events.publish(appointment.pullEvents());
      }
    }
  }

  /** Passe en NO_SHOW les rendez-vous confirmes dont la fenetre de consultation est close. */
  @Scheduled(
      fixedDelayString = "${tabib.appointment.no-show-scan-ms:300000}",
      initialDelayString = "${tabib.appointment.scan-initial-delay-ms:60000}")
  @Transactional
  public void markPastConfirmedAsNoShow() {
    Instant now = clock.instant();
    Instant closedBefore = now.minus(window.after());
    for (Appointment appointment : repository.findConfirmedStartingBefore(closedBefore)) {
      appointment.markNoShow(window, now);
      repository.save(appointment);
      events.publish(appointment.pullEvents());
    }
  }
}
