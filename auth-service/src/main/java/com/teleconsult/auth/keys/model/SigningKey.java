package com.teleconsult.auth.keys.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Paire de cles RSA de signature des JWT (partie publique exposee via JWKS). */
@Entity
@Table(name = "signing_keys")
public class SigningKey {

  @Id private String kid;

  @Column(name = "public_pem", nullable = false)
  private String publicPem;

  @Column(name = "private_pem", nullable = false)
  private String privatePem;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private SigningKeyStatus status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected SigningKey() {}

  private SigningKey(String kid, String publicPem, String privatePem, SigningKeyStatus status) {
    this.kid = kid;
    this.publicPem = publicPem;
    this.privatePem = privatePem;
    this.status = status;
    this.createdAt = Instant.now();
  }

  /** Cree une cle active. */
  public static SigningKey active(String kid, String publicPem, String privatePem) {
    return new SigningKey(kid, publicPem, privatePem, SigningKeyStatus.ACTIVE);
  }

  public void demoteToVerifyOnly() {
    this.status = SigningKeyStatus.VERIFY_ONLY;
  }

  public String kid() {
    return kid;
  }

  public String publicPem() {
    return publicPem;
  }

  public String privatePem() {
    return privatePem;
  }

  public SigningKeyStatus status() {
    return status;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof SigningKey key && Objects.equals(kid, key.kid);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(kid);
  }
}
