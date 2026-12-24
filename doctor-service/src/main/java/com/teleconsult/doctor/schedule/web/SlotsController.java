package com.teleconsult.doctor.schedule.web;

import com.teleconsult.doctor.schedule.service.AvailableSlotsResponse;
import com.teleconsult.doctor.schedule.service.SlotsService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Creneaux theoriques publics d'un medecin. */
@RestController
public class SlotsController {

  private final SlotsService slotsService;

  public SlotsController(SlotsService slotsService) {
    this.slotsService = slotsService;
  }

  @GetMapping("/api/doctors/{id}/slots")
  public AvailableSlotsResponse slots(
      @PathVariable UUID id, @RequestParam Instant from, @RequestParam Instant to) {
    return slotsService.availableSlots(id, from, to);
  }
}
