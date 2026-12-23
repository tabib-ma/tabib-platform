package com.teleconsult.auth.mfa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Code de secours MFA : empreinte BCrypt a usage unique. */
@Entity
@Table(name = "mfa_recovery_codes")
public class MfaRecoveryCode {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "code_hash", nullable = false, length = 72)
  private String codeHash;

  @Column(nullable = false)
  private boolean used;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected MfaRecoveryCode() {}

  public MfaRecoveryCode(UUID id, UUID userId, String codeHash) {
    this.id = id;
    this.userId = userId;
    this.codeHash = codeHash;
    this.used = false;
    this.createdAt = Instant.now();
  }

  public String codeHash() {
    return codeHash;
  }

  public boolean used() {
    return used;
  }

  public void markUsed() {
    this.used = true;
  }
}
