package com.teleconsult.appointment.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Données de test partagées : un patient, un médecin, un créneau le 15 janvier 2027 à 9 h 30 UTC.
 */
final class AppointmentFixtures {

  static final UUID PATIENT = UUID.fromString("11111111-1111-4111-8111-111111111111");
  static final UUID DOCTOR = UUID.fromString("22222222-2222-4222-8222-222222222222");
  static final UUID OTHER = UUID.fromString("44444444-4444-4444-8444-444444444444");
  static final UUID ID = UUID.fromString("33333333-3333-4333-8333-333333333333");
  static final Instant START = Instant.parse("2027-01-15T09:30:00Z");
  static final TimeSlot SLOT = TimeSlot.of(START, Duration.ofMinutes(30));
  static final Instant BOOKED_AT = Instant.parse("2027-01-10T08:00:00Z");
  static final String REASON = "Douleurs thoraciques à l'effort";

  private AppointmentFixtures() {}

  static Appointment pending() {
    Appointment appointment = Appointment.book(ID, PATIENT, DOCTOR, SLOT, REASON, BOOKED_AT);
    appointment.pullEvents();
    return appointment;
  }

  static Appointment confirmed() {
    Appointment appointment = pending();
    appointment.confirm(DOCTOR, BOOKED_AT.plusSeconds(60));
    appointment.pullEvents();
    return appointment;
  }

  static Appointment inProgress() {
    Appointment appointment = confirmed();
    appointment.startConsultation(DOCTOR, "salle-1", ConsultationWindow.standard(), START);
    appointment.pullEvents();
    return appointment;
  }
}
