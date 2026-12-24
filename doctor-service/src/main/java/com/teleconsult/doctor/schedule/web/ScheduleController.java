package com.teleconsult.doctor.schedule.web;

import com.teleconsult.doctor.schedule.command.ScheduleCommandService;
import com.teleconsult.doctor.schedule.command.WeeklySlotInput;
import com.teleconsult.doctor.schedule.query.AbsenceResponse;
import com.teleconsult.doctor.schedule.query.ScheduleQueryService;
import com.teleconsult.doctor.schedule.query.ScheduleResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Espace medecin : gestion de l'agenda hebdomadaire et des absences. */
@RestController
@RequestMapping("/api/doctors/me")
class ScheduleController {

  private final ScheduleCommandService commands;
  private final ScheduleQueryService queries;

  ScheduleController(ScheduleCommandService commands, ScheduleQueryService queries) {
    this.commands = commands;
    this.queries = queries;
  }

  @GetMapping("/schedule")
  ScheduleResponse schedule(@AuthenticationPrincipal Jwt jwt) {
    return queries.schedule(UUID.fromString(jwt.getSubject()));
  }

  @PutMapping("/schedule")
  ScheduleResponse replace(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScheduleRequest request) {
    UUID doctorId = UUID.fromString(jwt.getSubject());
    List<WeeklySlotInput> slots =
        request.weeklySlots().stream()
            .map(slot -> new WeeklySlotInput(slot.dayOfWeek(), slot.start(), slot.end()))
            .toList();
    commands.replaceSchedule(doctorId, request.timezone(), request.slotDurationMinutes(), slots);
    return queries.schedule(doctorId);
  }

  @PostMapping("/absences")
  @ResponseStatus(HttpStatus.CREATED)
  AbsenceResponse addAbsence(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AbsenceRequest request) {
    UUID doctorId = UUID.fromString(jwt.getSubject());
    return commands.addAbsence(doctorId, request.from(), request.to(), request.reason());
  }

  @DeleteMapping("/absences/{absenceId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void removeAbsence(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID absenceId) {
    commands.removeAbsence(UUID.fromString(jwt.getSubject()), absenceId);
  }
}
