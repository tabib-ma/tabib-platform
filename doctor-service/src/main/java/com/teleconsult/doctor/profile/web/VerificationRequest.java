package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.model.VerificationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corps de PATCH /api/admin/doctors/{id}/verification : VERIFIED ou REJECTED. */
public record VerificationRequest(
    @NotNull VerificationStatus status, @Size(max = 300) String comment) {}
