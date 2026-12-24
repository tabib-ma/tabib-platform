package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.service.RegistrationService;
import com.teleconsult.auth.account.service.UserProfileResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Inscription publique d'un compte. */
@RestController
public class RegisterController {

  private final RegistrationService registrationService;

  public RegisterController(RegistrationService registrationService) {
    this.registrationService = registrationService;
  }

  @PostMapping("/api/auth/register")
  @ResponseStatus(HttpStatus.CREATED)
  public UserProfileResponse register(
      @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
      @Valid @RequestBody RegisterRequest request) {
    return registrationService.register(
        request.email(),
        request.password(),
        request.firstName(),
        request.lastName(),
        request.phone(),
        request.role());
  }
}
