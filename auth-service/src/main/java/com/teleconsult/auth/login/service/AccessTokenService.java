package com.teleconsult.auth.login.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.config.AuthProperties;
import com.teleconsult.auth.keys.service.SigningKeyService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Emet les access tokens RS256 (15 min) conformes a jwt-claims.schema.json (ADR-19). */
@Service
public class AccessTokenService {

  private final JwtEncoder jwtEncoder;
  private final SigningKeyService signingKeyService;
  private final AuthProperties properties;

  public AccessTokenService(
      JwtEncoder jwtEncoder, SigningKeyService signingKeyService, AuthProperties properties) {
    this.jwtEncoder = jwtEncoder;
    this.signingKeyService = signingKeyService;
    this.properties = properties;
  }

  /** Construit un access token signe pour l'utilisateur. */
  public String issue(UserAccount user, boolean mfaSatisfied) {
    Instant now = Instant.now();
    Instant expiry = now.plus(properties.accessTokenTtl());
    List<String> roles = user.roles().stream().map(Role::name).toList();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(user.id().toString())
            .issuer(properties.issuer())
            .audience(List.of(properties.audience()))
            .issuedAt(now)
            .expiresAt(expiry)
            .id(UUID.randomUUID().toString())
            .claim("roles", roles)
            .claim("mfa", mfaSatisfied)
            .build();
    JwsHeader header =
        JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKeyService.activeKid()).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  /** Jeton MFA de courte duree a echanger sur /api/auth/mfa/verify. */
  public String issueMfaToken(UUID userId) {
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(userId.toString())
            .issuer(properties.issuer())
            .audience(List.of(properties.audience()))
            .issuedAt(now)
            .expiresAt(now.plus(properties.mfaTokenTtl()))
            .id(UUID.randomUUID().toString())
            .claim("scope", "mfa")
            .build();
    JwsHeader header =
        JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKeyService.activeKid()).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  /** Duree de validite de l'access token, en secondes. */
  public long expiresInSeconds() {
    return properties.accessTokenTtl().toSeconds();
  }
}
