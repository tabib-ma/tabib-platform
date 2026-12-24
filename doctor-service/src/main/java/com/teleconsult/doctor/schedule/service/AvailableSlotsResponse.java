package com.teleconsult.doctor.schedule.service;

import java.util.List;

/** Creneaux theoriques d'un medecin (GET /api/doctors/{id}/slots). */
public record AvailableSlotsResponse(String doctorId, int slotDurationMinutes, List<Slot> slots) {

  /** Un creneau : instant de debut et de fin (ISO 8601, UTC). */
  public record Slot(String startAt, String endAt) {}
}
