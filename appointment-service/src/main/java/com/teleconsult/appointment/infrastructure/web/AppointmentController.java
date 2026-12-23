package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.command.BookAppointmentHandler;
import com.teleconsult.appointment.application.command.BookCommand;
import com.teleconsult.appointment.application.query.AppointmentDetailResponse;
import com.teleconsult.appointment.application.query.AppointmentPageResponse;
import com.teleconsult.appointment.application.query.AppointmentQueryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Rendez-vous du patient : reservation, liste personnelle et detail. */
@RestController
@RequestMapping("/api/appointments")
class AppointmentController {

  private final BookAppointmentHandler bookHandler;
  private final AppointmentQueryService queries;

  AppointmentController(BookAppointmentHandler bookHandler, AppointmentQueryService queries) {
    this.bookHandler = bookHandler;
    this.queries = queries;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  AppointmentDetailResponse book(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader("Idempotency-Key") String idempotencyKey,
      @Valid @RequestBody BookAppointmentRequest request) {
    UUID patientId = UUID.fromString(jwt.getSubject());
    BookCommand command =
        new BookCommand(patientId, request.doctorId(), request.startAt(), request.reason());
    UUID id = bookHandler.handle(command);
    return queries.detail(patientId, false, id);
  }

  @GetMapping("/me")
  AppointmentPageResponse mine(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return queries.myAppointments(UUID.fromString(jwt.getSubject()), page, size);
  }

  @GetMapping("/{id}")
  AppointmentDetailResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    List<String> roles = jwt.getClaimAsStringList("roles");
    boolean admin = roles != null && roles.contains("ADMIN");
    return queries.detail(UUID.fromString(jwt.getSubject()), admin, id);
  }
}
