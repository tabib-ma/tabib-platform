package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.query.AppointmentStatsResponse;
import com.teleconsult.appointment.application.query.AppointmentStatsService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Statistiques des rendez-vous, reservees aux administrateurs. */
@RestController
class AdminStatsController {

  private final AppointmentStatsService service;

  AdminStatsController(AppointmentStatsService service) {
    this.service = service;
  }

  @GetMapping("/api/admin/appointments/stats")
  AppointmentStatsResponse stats(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return service.between(from, to);
  }
}
