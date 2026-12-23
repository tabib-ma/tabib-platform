package com.teleconsult.auth.login.web;

import com.teleconsult.auth.login.service.LoginResult;
import com.teleconsult.auth.login.service.LoginService;
import com.teleconsult.auth.login.service.RefreshTokenService;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Sessions : connexion, rotation du refresh token, deconnexion. */
@RestController
public class LoginController {

  private final LoginService loginService;
  private final RefreshTokenService refreshTokenService;

  public LoginController(LoginService loginService, RefreshTokenService refreshTokenService) {
    this.loginService = loginService;
    this.refreshTokenService = refreshTokenService;
  }

  @PostMapping("/api/auth/login")
  public ResponseEntity<Object> login(@Valid @RequestBody LoginRequest request) {
    return toResponse(loginService.login(request.email(), request.password()));
  }

  @PostMapping("/api/auth/refresh")
  public ResponseEntity<Object> refresh(
      @CookieValue(name = "refresh_token", required = false) String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw new AuthException(AuthErrorCode.REFRESH_INVALID, "Refresh absent.");
    }
    return toResponse(loginService.refresh(refreshToken));
  }

  @PostMapping("/api/auth/logout")
  public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt) {
    loginService.logout(UUID.fromString(jwt.getSubject()));
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, refreshTokenService.clearCookie().toString())
        .build();
  }

  private ResponseEntity<Object> toResponse(LoginResult result) {
    if (result.mfaRequired()) {
      return ResponseEntity.ok(new MfaRequiredResponse(true, result.mfaToken()));
    }
    ResponseCookie cookie = refreshTokenService.cookie(result.refreshToken());
    TokenResponse body = TokenResponse.bearer(result.accessToken(), result.expiresIn());
    return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(body);
  }
}
