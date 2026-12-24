package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.command.AppointmentDecisionHandler;
import com.teleconsult.appointment.application.command.BookAppointmentHandler;
import com.teleconsult.appointment.application.command.BookCommand;
import com.teleconsult.appointment.application.query.AppointmentDetailResponse;
import com.teleconsult.appointment.application.query.AppointmentPageResponse;
import com.teleconsult.appointment.application.query.AppointmentQueryService;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.platform.security.CurrentUser;
import com.teleconsult.platform.security.RequireMfa;
import com.teleconsult.platform.security.Role;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Rendez-vous. Contrat : contracts/openapi/appointment-service.yaml. */
@RestController
@RequestMapping("/api/appointments")
class AppointmentController {

  private final BookAppointmentHandler bookHandler;
  private final AppointmentDecisionHandler decisions;
  private final AppointmentQueryService queries;

  AppointmentController(
      BookAppointmentHandler bookHandler,
      AppointmentDecisionHandler decisions,
      AppointmentQueryService queries) {
    this.bookHandler = bookHandler;
    this.decisions = decisions;
    this.queries = queries;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  AppointmentDetailResponse book(
      CurrentUser user,
      @RequestHeader("Idempotency-Key") String idempotencyKey,
      @Valid @RequestBody BookAppointmentRequest request) {
    UUID patientId = user.id();
    BookCommand command =
        new BookCommand(
            patientId, request.doctorId(), request.startAt(), request.reason(), idempotencyKey);
    UUID id = bookHandler.handle(command);
    return queries.detail(patientId, false, id);
  }

  @GetMapping("/me")
  AppointmentPageResponse mine(
      CurrentUser user,
      @RequestParam(required = false) AppointmentStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return queries.myAppointments(user.id(), status, page, size);
  }

  @GetMapping("/{id}")
  AppointmentDetailResponse detail(CurrentUser user, @PathVariable UUID id) {
    return queries.detail(user.id(), user.hasRole(Role.ADMIN), id);
  }

  @RequireMfa
  @PatchMapping("/{id}/confirm")
  AppointmentDetailResponse confirm(CurrentUser user, @PathVariable UUID id) {
    decisions.confirm(user.id(), id);
    return queries.detail(user.id(), false, id);
  }

  @RequireMfa
  @PatchMapping("/{id}/reject")
  AppointmentDetailResponse reject(
      CurrentUser user, @PathVariable UUID id, @Valid @RequestBody RejectRequest request) {
    decisions.reject(user.id(), id, request.reason());
    return queries.detail(user.id(), false, id);
  }

  @PatchMapping("/{id}/cancel")
  AppointmentDetailResponse cancel(
      CurrentUser user, @PathVariable UUID id, @Valid @RequestBody CancelRequest request) {
    decisions.cancel(user.id(), id, request.reason());
    return queries.detail(user.id(), false, id);
  }
}
