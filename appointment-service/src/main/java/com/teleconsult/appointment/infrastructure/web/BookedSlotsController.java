package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.query.AppointmentQueryService;
import com.teleconsult.appointment.application.query.BookedSlotsResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Creneaux deja pris d'un medecin : lecture publique, sans donnee patient. */
@RestController
class BookedSlotsController {

  private final AppointmentQueryService queries;

  BookedSlotsController(AppointmentQueryService queries) {
    this.queries = queries;
  }

  @GetMapping("/api/doctors/{doctorId}/booked-slots")
  BookedSlotsResponse bookedSlots(
      @PathVariable UUID doctorId, @RequestParam Instant from, @RequestParam Instant to) {
    return queries.bookedSlots(doctorId, from, to);
  }
}
