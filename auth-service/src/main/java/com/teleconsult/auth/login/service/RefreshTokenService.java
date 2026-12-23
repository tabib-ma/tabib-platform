package com.teleconsult.auth.login.service;

import com.teleconsult.auth.config.AuthProperties;
import com.teleconsult.auth.login.model.RefreshToken;
import com.teleconsult.auth.login.repository.RefreshTokenRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cree, fait tourner et revoque les refresh tokens (cookie HttpOnly, rotation, anti-rejeu). */
@Service
public class RefreshTokenService {

  private static final String COOKIE_NAME = "refresh_token";
  private static final String COOKIE_PATH = "/api/auth/refresh";
  private static final SecureRandom RANDOM = new SecureRandom();

  private final RefreshTokenRepository repository;
  private final AuthProperties properties;

  public RefreshTokenService(RefreshTokenRepository repository, AuthProperties properties) {
    this.repository = repository;
    this.properties = properties;
  }

  /** Cree une nouvelle famille de refresh tokens pour une connexion. */
  @Transactional
  public String issueNewFamily(UUID userId) {
    String raw = newRawToken();
    Instant expiry = Instant.now().plus(properties.refreshTokenTtl());
    repository.save(RefreshToken.newFamily(userId, hash(raw), expiry));
    return raw;
  }

  /** Valide un refresh token, le fait tourner et renvoie le resultat. */
  @Transactional
  public Rotation rotate(String rawToken) {
    String tokenHash = hash(rawToken);
    RefreshToken current =
        repository.findByTokenHash(tokenHash).orElseThrow(() -> invalid("Refresh inconnu."));
    if (current.revoked()) {
      repository.revokeFamily(current.familyId());
      throw new AuthException(AuthErrorCode.REFRESH_REUSED, "Refresh deja utilise.");
    }
    if (!current.isUsable(Instant.now())) {
      throw invalid("Refresh expire.");
    }
    String raw = newRawToken();
    Instant expiry = Instant.now().plus(properties.refreshTokenTtl());
    RefreshToken next = current.rotate(hash(raw), expiry);
    repository.save(current);
    repository.save(next);
    return new Rotation(current.userId(), raw);
  }

  /** Revoque toute la famille a laquelle appartient le refresh token. */
  @Transactional
  public void revoke(String rawToken) {
    repository
        .findByTokenHash(hash(rawToken))
        .ifPresent(token -> repository.revokeFamily(token.familyId()));
  }

  /** Cookie portant le refresh token. */
  public ResponseCookie cookie(String rawToken) {
    return ResponseCookie.from(COOKIE_NAME, rawToken)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path(COOKIE_PATH)
        .maxAge(properties.refreshTokenTtl())
        .build();
  }

  /** Cookie vide pour la deconnexion. */
  public ResponseCookie clearCookie() {
    return ResponseCookie.from(COOKIE_NAME, "")
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path(COOKIE_PATH)
        .maxAge(0)
        .build();
  }

  public String cookieName() {
    return COOKIE_NAME;
  }

  private static AuthException invalid(String message) {
    return new AuthException(AuthErrorCode.REFRESH_INVALID, message);
  }

  private static String newRawToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static String hash(String raw) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] out = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(out);
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 indisponible.", ex);
    }
  }

  /** Resultat d'une rotation : utilisateur et nouveau jeton brut. */
  public record Rotation(UUID userId, String rawToken) {}
}
