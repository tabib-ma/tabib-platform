package com.teleconsult.appointment.infrastructure.web;

import jakarta.validation.constraints.Size;

/** Corps de PATCH /api/appointments/{id}/cancel : motif facultatif. */
public record CancelRequest(@Size(max = 300) String reason) {}
