package com.teleconsult.doctor.schedule.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Corps de POST /api/doctors/me/absences. Le motif reste prive. */
public record AbsenceRequest(
    @NotNull Instant from, @NotNull Instant to, @Size(max = 200) String reason) {}
