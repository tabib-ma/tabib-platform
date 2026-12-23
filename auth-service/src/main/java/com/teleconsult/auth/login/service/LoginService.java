package com.teleconsult.auth.login.service;

import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.login.model.LoginAttempt;
import com.teleconsult.auth.login.repository.LoginAttemptRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Connexion : verrouillage apres echecs, verification des identifiants, emission des jetons. */
@Service
public class LoginService {

  private static final int MAX_FAILURES = 5;
  private static final Duration WINDOW = Duration.ofMinutes(15);

  private final UserAccountRepository userRepository;
  private final LoginAttemptRepository attemptRepository;
  private final PasswordEncoder passwordEncoder;
  private final AccessTokenService accessTokenService;
  private final RefreshTokenService refreshTokenService;

  public LoginService(
      UserAccountRepository userRepository,
      LoginAttemptRepository attemptRepository,
      PasswordEncoder passwordEncoder,
      AccessTokenService accessTokenService,
      RefreshTokenService refreshTokenService) {
    this.userRepository = userRepository;
    this.attemptRepository = attemptRepository;
    this.passwordEncoder = passwordEncoder;
    this.accessTokenService = accessTokenService;
    this.refreshTokenService = refreshTokenService;
  }

  /**
   * Verifie les identifiants et emet les jetons, ou signale que la MFA est requise. Un refus
   * n'annule pas la transaction : la tentative ratee doit rester enregistree.
   */
  @Transactional(noRollbackFor = AuthException.class)
  public LoginResult login(String email, String password) {
    String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    Instant since = Instant.now().minus(WINDOW);
    if (attemptRepository.countRecentFailures(normalizedEmail, since) >= MAX_FAILURES) {
      throw new AuthException(AuthErrorCode.ACCOUNT_LOCKED, "Trop de tentatives.");
    }
    Optional<UserAccount> found = userRepository.findByEmail(normalizedEmail);
    if (found.isEmpty() || !matches(found.get(), password)) {
      attemptRepository.save(LoginAttempt.of(normalizedEmail, false));
      throw new AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Identifiants incorrects.");
    }
    UserAccount user = found.get();
    attemptRepository.save(LoginAttempt.of(normalizedEmail, true));
    if (user.mfaEnabled()) {
      return LoginResult.mfaRequired(accessTokenService.issueMfaToken(user.id()));
    }
    return issueTokens(user);
  }

  /** Rejoue un refresh token valide : rotation et nouvel access token. */
  @Transactional(noRollbackFor = AuthException.class)
  public LoginResult refresh(String rawRefreshToken) {
    RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
    UserAccount user =
        userRepository
            .findById(rotation.userId())
            .orElseThrow(() -> new AuthException(AuthErrorCode.REFRESH_INVALID, "Compte absent."));
    if (user.status() == UserStatus.DISABLED) {
      refreshTokenService.revokeAll(user.id());
      throw new AuthException(AuthErrorCode.REFRESH_INVALID, "Compte desactive.");
    }
    String accessToken = accessTokenService.issue(user, false);
    long expiresIn = accessTokenService.expiresInSeconds();
    return LoginResult.tokens(accessToken, rotation.rawToken(), expiresIn);
  }

  /**
   * Révoque toutes les sessions du compte. Le cookie du refresh token a pour chemin
   * /api/auth/refresh (contrat) : le navigateur ne l'envoie pas à /api/auth/logout.
   */
  public void logout(UUID userId) {
    refreshTokenService.revokeAll(userId);
  }

  private LoginResult issueTokens(UserAccount user) {
    String accessToken = accessTokenService.issue(user, false);
    String refreshToken = refreshTokenService.issueNewFamily(user.id());
    return LoginResult.tokens(accessToken, refreshToken, accessTokenService.expiresInSeconds());
  }

  private boolean matches(UserAccount user, String password) {
    if (user.status() == UserStatus.DISABLED) {
      return false;
    }
    return password != null && passwordEncoder.matches(password, user.passwordHash());
  }
}
