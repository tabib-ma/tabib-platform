package com.teleconsult.auth.login.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Refresh token persiste, membre d'une famille (rotation + detection de reutilisation). */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "family_id", nullable = false)
  private UUID familyId;

  @Column(name = "token_hash", nullable = false, unique = true)
  private String tokenHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(nullable = false)
  private boolean revoked;

  @Column(name = "replaced_by")
  private UUID replacedBy;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected RefreshToken() {}

  private RefreshToken(UUID id, UUID userId, UUID familyId, String tokenHash, Instant expiresAt) {
    this.id = id;
    this.userId = userId;
    this.familyId = familyId;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.revoked = false;
    this.createdAt = Instant.now();
  }

  /** Cree le premier token d'une nouvelle famille. */
  public static RefreshToken newFamily(UUID userId, String tokenHash, Instant expiresAt) {
    return new RefreshToken(UUID.randomUUID(), userId, UUID.randomUUID(), tokenHash, expiresAt);
  }

  /** Cree le token suivant dans la meme famille (rotation). */
  public RefreshToken rotate(String nextHash, Instant nextExpiry) {
    RefreshToken next = new RefreshToken(UUID.randomUUID(), userId, familyId, nextHash, nextExpiry);
    this.revoked = true;
    this.replacedBy = next.id;
    return next;
  }

  public void revoke() {
    this.revoked = true;
  }

  public boolean isUsable(Instant now) {
    return !revoked && expiresAt.isAfter(now);
  }

  public UUID id() {
    return id;
  }

  public UUID userId() {
    return userId;
  }

  public UUID familyId() {
    return familyId;
  }

  public boolean revoked() {
    return revoked;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof RefreshToken token && Objects.equals(id, token.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
