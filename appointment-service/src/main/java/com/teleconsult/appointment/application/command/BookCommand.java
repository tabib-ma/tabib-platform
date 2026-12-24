package com.teleconsult.appointment.application.command;

import java.time.Instant;
import java.util.UUID;

/**
 * Demande de reservation : le patient est l'utilisateur authentifie, jamais fourni par le client.
 */
public record BookCommand(
    UUID patientId, UUID doctorId, Instant startAt, String reason, String idempotencyKey) {}
