package com.teleconsult.auth.mfa.web;

import com.teleconsult.auth.mfa.service.MfaConfirmResponse;
import com.teleconsult.auth.mfa.service.MfaEnrollmentService;
import com.teleconsult.auth.mfa.service.MfaSetupResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Enrolement MFA du compte authentifie : preparation et activation. */
@RestController
@RequestMapping("/api/auth/mfa")
class MfaController {

  private final MfaEnrollmentService service;

  MfaController(MfaEnrollmentService service) {
    this.service = service;
  }

  @PostMapping("/setup")
  MfaSetupResponse setup(@AuthenticationPrincipal Jwt jwt) {
    return service.setup(UUID.fromString(jwt.getSubject()));
  }

  @PostMapping("/confirm")
  MfaConfirmResponse confirm(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MfaConfirmRequest request) {
    return service.confirm(UUID.fromString(jwt.getSubject()), request.code());
  }
}
