package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.query.AppointmentStatsResponse;
import com.teleconsult.appointment.application.query.AppointmentStatsService;
import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    requireAdmin(jwt);
    return service.between(from, to);
  }

  private static void requireAdmin(Jwt jwt) {
    List<String> roles = jwt.getClaimAsStringList("roles");
    if (roles == null || !roles.contains("ADMIN")) {
      throw new AppointmentException(
          AppointmentErrorCode.FORBIDDEN, "Acces reserve aux administrateurs.");
    }
  }
}
