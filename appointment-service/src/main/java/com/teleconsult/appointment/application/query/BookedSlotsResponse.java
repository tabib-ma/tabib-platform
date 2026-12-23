package com.teleconsult.appointment.application.query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Creneaux deja pris d'un medecin (public), sans aucune donnee patient ni motif. */
public record BookedSlotsResponse(UUID doctorId, List<Slot> slots) {

  public record Slot(Instant startAt, Instant endAt) {}
}
