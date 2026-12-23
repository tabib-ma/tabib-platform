package com.teleconsult.appointment.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de PATCH /api/appointments/{id}/reject : motif obligatoire. */
public record RejectRequest(@NotBlank @Size(max = 300) String reason) {}
