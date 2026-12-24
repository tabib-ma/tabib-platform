package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.model.ConsultationMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Corps de PUT /api/doctors/me. slotDurationMinutes absent conserve la valeur actuelle. */
public record UpdateProfileRequest(
    @NotBlank @Size(min = 3, max = 120) String displayName,
    @Size(max = 1000) String bio,
    @NotBlank @Pattern(regexp = "^[A-Z0-9-]{4,30}$") String licenseNumber,
    @NotEmpty @Size(min = 1, max = 3) List<String> specialtyCodes,
    @NotNull ConsultationMode consultationMode,
    @Min(10) @Max(120) Integer slotDurationMinutes) {}
