package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.service.AccountQueryService;
import com.teleconsult.auth.account.service.UserProfileResponse;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Profil du compte connecte. */
@RestController
public class MeController {

  private final AccountQueryService accountQueryService;

  public MeController(AccountQueryService accountQueryService) {
    this.accountQueryService = accountQueryService;
  }

  @GetMapping("/api/auth/me")
  public UserProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
    return accountQueryService.profile(UUID.fromString(jwt.getSubject()));
  }
}
