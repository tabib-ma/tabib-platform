package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.command.DoctorMeService;
import com.teleconsult.doctor.profile.query.DoctorMeResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Espace medecin : le medecin consulte et met a jour sa propre fiche. */
@RestController
@RequestMapping("/api/doctors/me")
class DoctorMeController {

  private final DoctorMeService service;

  DoctorMeController(DoctorMeService service) {
    this.service = service;
  }

  @GetMapping
  DoctorMeResponse me(@AuthenticationPrincipal Jwt jwt) {
    return service.me(UUID.fromString(jwt.getSubject()));
  }

  @PutMapping
  DoctorMeResponse update(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
    return service.update(
        UUID.fromString(jwt.getSubject()),
        request.displayName(),
        request.bio(),
        request.licenseNumber(),
        request.consultationMode(),
        request.slotDurationMinutes(),
        request.specialtyCodes());
  }
}
