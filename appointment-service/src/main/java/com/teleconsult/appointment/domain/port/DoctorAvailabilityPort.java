package com.teleconsult.appointment.domain.port;

import com.teleconsult.appointment.domain.model.TimeSlot;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Port vers doctor-service : donne le creneau theorique aligne sur startAt si le medecin est
 * verifie et ouvert a cette heure, sinon vide (le rendez-vous est alors refuse).
 */
public interface DoctorAvailabilityPort {

  Optional<TimeSlot> bookableSlot(UUID doctorId, Instant startAt);
}
