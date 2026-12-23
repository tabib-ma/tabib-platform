package com.teleconsult.auth.login.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Trace d'une tentative de connexion, pour le verrouillage apres echecs repetes. */
@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

  @Id private UUID id;

  @Column(nullable = false)
  private String email;

  @Column(nullable = false)
  private boolean successful;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected LoginAttempt() {}

  private LoginAttempt(UUID id, String email, boolean successful) {
    this.id = id;
    this.email = email;
    this.successful = successful;
    this.createdAt = Instant.now();
  }

  public static LoginAttempt of(String email, boolean successful) {
    return new LoginAttempt(UUID.randomUUID(), email, successful);
  }

  public boolean successful() {
    return successful;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof LoginAttempt attempt && Objects.equals(id, attempt.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
