package com.teleconsult.doctor.specialty.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Corps de POST/PUT /api/admin/specialties. active absent vaut true. */
public record SpecialtyRequest(
    @NotBlank @Pattern(regexp = "^[A-Z]+(_[A-Z]+)*$") String code,
    @NotBlank @Size(min = 2, max = 80) String name,
    Boolean active) {

  public boolean activeOrDefault() {
    return active == null || active;
  }
}
