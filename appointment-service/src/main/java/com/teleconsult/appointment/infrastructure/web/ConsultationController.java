package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.command.ConsultationHandler;
import com.teleconsult.appointment.application.command.ConsultationJoinResponse;
import com.teleconsult.appointment.application.query.AppointmentDetailResponse;
import com.teleconsult.appointment.application.query.AppointmentQueryService;
import com.teleconsult.platform.security.CurrentUser;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Téléconsultation. Contrat : contracts/http/appointment/consultation-join.schema.json. */
@RestController
@RequestMapping("/api/appointments/{id}/consultation")
class ConsultationController {

  private final ConsultationHandler consultation;
  private final AppointmentQueryService queries;

  ConsultationController(ConsultationHandler consultation, AppointmentQueryService queries) {
    this.consultation = consultation;
    this.queries = queries;
  }

  @PostMapping("/start")
  ConsultationJoinResponse start(CurrentUser user, @PathVariable UUID id) {
    consultation.start(user.id(), id);
    return consultation.join(user.id(), id);
  }

  @GetMapping("/join")
  ConsultationJoinResponse join(CurrentUser user, @PathVariable UUID id) {
    return consultation.join(user.id(), id);
  }

  @PostMapping("/end")
  AppointmentDetailResponse end(CurrentUser user, @PathVariable UUID id) {
    consultation.complete(user.id(), id);
    return queries.detail(user.id(), false, id);
  }
}
