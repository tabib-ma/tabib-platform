package com.teleconsult.auth.mfa.web;

import com.teleconsult.auth.login.service.LoginResult;
import com.teleconsult.auth.login.service.RefreshTokenService;
import com.teleconsult.auth.login.web.TokenResponse;
import com.teleconsult.auth.mfa.service.MfaVerifyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Deuxieme etape de connexion MFA : echange le jeton MFA et le code contre des jetons complets. */
@RestController
class MfaVerifyController {

  private final MfaVerifyService verifyService;
  private final RefreshTokenService refreshTokenService;

  MfaVerifyController(MfaVerifyService verifyService, RefreshTokenService refreshTokenService) {
    this.verifyService = verifyService;
    this.refreshTokenService = refreshTokenService;
  }

  @PostMapping("/api/auth/mfa/verify")
  ResponseEntity<Object> verify(@Valid @RequestBody MfaVerifyRequest request) {
    LoginResult result =
        verifyService.verify(request.mfaToken(), request.code(), request.recoveryCode());
    ResponseCookie cookie = refreshTokenService.cookie(result.refreshToken());
    TokenResponse body = TokenResponse.bearer(result.accessToken(), result.expiresIn());
    return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(body);
  }
}
