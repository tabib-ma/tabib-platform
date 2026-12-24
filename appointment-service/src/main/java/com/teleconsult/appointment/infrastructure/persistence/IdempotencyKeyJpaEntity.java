package com.teleconsult.appointment.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Cle d'idempotence persistee ; confinee a l'adaptateur de persistance (onion). */
@Entity
@Table(name = "idempotency_keys")
class IdempotencyKeyJpaEntity {

  @Id
  @Column(name = "idempotency_key", length = 200)
  private String key;

  @Column(name = "owner_id", nullable = false)
  private UUID ownerId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected IdempotencyKeyJpaEntity() {}

  IdempotencyKeyJpaEntity(String key, UUID ownerId, Instant createdAt) {
    this.key = key;
    this.ownerId = ownerId;
    this.createdAt = createdAt;
  }
}
