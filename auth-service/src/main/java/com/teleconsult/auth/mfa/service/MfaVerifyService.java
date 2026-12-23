package com.teleconsult.auth.mfa.service;

import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.login.service.LoginResult;
import com.teleconsult.auth.login.service.LoginService;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

/** Verifie le second facteur a la connexion (TOTP ou code de secours) et emet les jetons. */
@Service
public class MfaVerifyService {

  private final JwtDecoder jwtDecoder;
  private final UserAccountRepository users;
  private final TotpService totp;
  private final RecoveryCodeService recoveryCodes;
  private final LoginService loginService;

  public MfaVerifyService(
      JwtDecoder jwtDecoder,
      UserAccountRepository users,
      TotpService totp,
      RecoveryCodeService recoveryCodes,
      LoginService loginService) {
    this.jwtDecoder = jwtDecoder;
    this.users = users;
    this.totp = totp;
    this.recoveryCodes = recoveryCodes;
    this.loginService = loginService;
  }

  public LoginResult verify(String mfaToken, String code, String recoveryCode) {
    UUID userId = validateMfaToken(mfaToken);
    UserAccount user = users.findById(userId).orElseThrow(MfaVerifyService::invalidCode);
    if (!user.mfaEnabled() || user.mfaSecret() == null) {
      throw new AuthException(AuthErrorCode.MFA_INVALID_CODE, "MFA non activee.");
    }
    boolean accepted;
    if (recoveryCode != null && !recoveryCode.isBlank()) {
      accepted = recoveryCodes.consume(userId, recoveryCode);
    } else {
      accepted = totp.verify(user.mfaSecret(), code);
    }
    if (!accepted) {
      throw new AuthException(AuthErrorCode.MFA_INVALID_CODE, "Code invalide.");
    }
    return loginService.completeMfa(user);
  }

  private UUID validateMfaToken(String mfaToken) {
    if (mfaToken == null || mfaToken.isBlank()) {
      throw new AuthException(AuthErrorCode.MFA_TOKEN_EXPIRED, "Jeton MFA absent.");
    }
    try {
      Jwt jwt = jwtDecoder.decode(mfaToken);
      if (!"mfa".equals(jwt.getClaimAsString("scope"))) {
        throw new AuthException(AuthErrorCode.MFA_TOKEN_EXPIRED, "Jeton MFA invalide.");
      }
      return UUID.fromString(jwt.getSubject());
    } catch (JwtException invalidToken) {
      throw new AuthException(AuthErrorCode.MFA_TOKEN_EXPIRED, "Jeton MFA invalide ou expire.");
    }
  }

  private static AuthException invalidCode() {
    return new AuthException(AuthErrorCode.MFA_INVALID_CODE, "Code invalide.");
  }
}
