package com.teleconsult.doctor.specialty.service;

import com.teleconsult.doctor.specialty.model.Specialty;

/** Element de GET /api/specialties (code stable, nom affichable). */
public record SpecialtyResponse(String code, String name) {

  public static SpecialtyResponse from(Specialty specialty) {
    return new SpecialtyResponse(specialty.code(), specialty.name());
  }
}
