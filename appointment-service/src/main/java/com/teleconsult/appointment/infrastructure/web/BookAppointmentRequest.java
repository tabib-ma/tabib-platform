package com.teleconsult.appointment.infrastructure.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Corps de POST /api/appointments : le patient vient du jeton, jamais du client. */
public record BookAppointmentRequest(
    @NotNull UUID doctorId, @NotNull Instant startAt, @Size(max = 500) String reason) {}
