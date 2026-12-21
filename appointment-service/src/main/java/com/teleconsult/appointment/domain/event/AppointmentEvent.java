package com.teleconsult.appointment.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement métier d'un rendez-vous (doc §7.7, contracts/events/appointment-event.schema.json).
 * Identifiants, horaire et statut seulement : jamais le motif de consultation.
 */
public sealed interface AppointmentEvent
    permits AppointmentCreated,
        AppointmentConfirmed,
        AppointmentRejected,
        AppointmentCancelled,
        AppointmentReminderDue,
        ConsultationStarted,
        ConsultationCompleted,
        AppointmentNoShow {

  UUID appointmentId();

  UUID patientId();

  UUID doctorId();

  Instant startAt();

  Instant occurredAt();

  /** Valeur de eventType dans l'enveloppe. */
  String type();

  /** Statut du rendez-vous après l'événement (payload.status). */
  String status();
}
