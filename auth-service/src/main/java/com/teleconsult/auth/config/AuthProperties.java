package com.teleconsult.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parametres de securite d'auth-service (prefixe tabib.security). */
@ConfigurationProperties(prefix = "tabib.security")
public record AuthProperties(
    boolean mfaRequired,
    Duration accessTokenTtl,
    Duration refreshTokenTtl,
    Duration mfaTokenTtl,
    String issuer,
    String audience,
    String phoneKey) {

  public AuthProperties {
    accessTokenTtl = accessTokenTtl == null ? Duration.ofSeconds(900) : accessTokenTtl;
    refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(30) : refreshTokenTtl;
    mfaTokenTtl = mfaTokenTtl == null ? Duration.ofMinutes(5) : mfaTokenTtl;
    issuer = issuer == null ? "https://tabib.ma/auth" : issuer;
    audience = audience == null ? "tabib-api" : audience;
  }
}
