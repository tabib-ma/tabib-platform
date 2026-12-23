package com.teleconsult.appointment.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Vue en lecture d'un rendez-vous (cote requete), avec la date de creation. Donnee pure. */
public record AppointmentSnapshot(
    UUID id,
    UUID patientId,
    UUID doctorId,
    Instant startAt,
    Instant endAt,
    AppointmentStatus status,
    String reason,
    String cancelReason,
    Instant createdAt) {}
