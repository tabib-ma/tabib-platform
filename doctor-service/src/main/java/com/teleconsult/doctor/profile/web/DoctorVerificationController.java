package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.command.DoctorVerificationService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Verification des medecins par l'administration. */
@RestController
class DoctorVerificationController {

  private final DoctorVerificationService service;

  DoctorVerificationController(DoctorVerificationService service) {
    this.service = service;
  }

  @PatchMapping("/api/admin/doctors/{id}/verification")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void verify(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID id,
      @Valid @RequestBody VerificationRequest request) {
    requireAdmin(jwt);
    service.verify(id, request.status(), request.comment());
  }

  private static void requireAdmin(Jwt jwt) {
    List<String> roles = jwt.getClaimAsStringList("roles");
    if (roles == null || !roles.contains("ADMIN")) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acces reserve aux administrateurs.");
    }
  }
}
