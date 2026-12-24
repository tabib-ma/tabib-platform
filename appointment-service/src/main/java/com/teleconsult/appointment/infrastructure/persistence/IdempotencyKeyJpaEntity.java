package com.teleconsult.appointment.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Cle d'idempotence persistee ; confinee a l'adaptateur de persistance (onion).
 *
 * <p>La cle est un identifiant assigne a la main : sans {@link Persistable}, Spring Data ferait un
 * {@code merge} (SELECT puis UPDATE) au lieu d'un {@code persist}, et le rejeu d'une cle existante
 * ne leverait aucune violation d'unicite. On force donc {@code isNew() == true} pour qu'un INSERT
 * soit toujours tente, et que le rejeu echoue bien sur la contrainte d'unicite.
 */
@Entity
@Table(name = "idempotency_keys")
class IdempotencyKeyJpaEntity implements Persistable<String> {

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

  @Override
  public String getId() {
    return key;
  }

  @Override
  @Transient
  public boolean isNew() {
    return true;
  }
}
