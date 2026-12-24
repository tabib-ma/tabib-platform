package com.teleconsult.assistant.domain.model;

import java.util.List;
import java.util.UUID;

/** Médecin vérifié. Contrat : contracts/http/doctor/doctor-card.schema.json. */
public record DoctorCard(
    UUID id,
    String displayName,
    List<Specialty> specialties,
    String consultationMode,
    int slotDurationMinutes) {

  public DoctorCard {
    specialties = List.copyOf(specialties);
  }

  /** Contrat : contracts/http/doctor/specialty.schema.json. */
  public record Specialty(String code, String name) {}
}
