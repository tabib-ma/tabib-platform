package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.port.IdempotencyStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

/**
 * Reservation d'une cle d'idempotence appuyee sur la contrainte d'unicite de la base : l'insertion
 * d'une cle deja presente leve une violation d'integrite, interpretee comme un rejeu.
 */
@Repository
class IdempotencyStoreAdapter implements IdempotencyStore {

  private final IdempotencyKeyJpaRepository repository;

  IdempotencyStoreAdapter(IdempotencyKeyJpaRepository repository) {
    this.repository = repository;
  }

  @Override
  public boolean reserveNew(String key, UUID ownerId) {
    try {
      repository.saveAndFlush(new IdempotencyKeyJpaEntity(key, ownerId, Instant.now()));
      return true;
    } catch (DataIntegrityViolationException alreadyReserved) {
      return false;
    }
  }
}
