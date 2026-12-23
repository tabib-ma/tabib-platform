package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.appointment.application.command.ConsultationHandler;
import com.teleconsult.appointment.application.command.ConsultationJoinResponse;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Teleconsultation d'un rendez-vous : demarrage, acces a la salle, fin. */
@RestController
@RequestMapping("/api/appointments/{id}/consultation")
class ConsultationController {

  private final ConsultationHandler consultation;

  ConsultationController(ConsultationHandler consultation) {
    this.consultation = consultation;
  }

  @PatchMapping("/start")
  void start(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    consultation.start(UUID.fromString(jwt.getSubject()), id);
  }

  @GetMapping("/join")
  ConsultationJoinResponse join(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    return consultation.join(UUID.fromString(jwt.getSubject()), id);
  }

  @PatchMapping("/end")
  void end(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    consultation.complete(UUID.fromString(jwt.getSubject()), id);
  }
}
