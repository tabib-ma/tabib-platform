package com.teleconsult.appointment.domain.port;

import java.util.UUID;

/**
 * Registre des cles d'idempotence. Garantit qu'une meme cle, pour un meme proprietaire, n'est
 * reservee qu'une seule fois : le second appel identique est rejete sans creer de doublon.
 */
public interface IdempotencyStore {

  /**
   * Tente de reserver la cle pour ce proprietaire.
   *
   * @return true si la cle vient d'etre reservee, false si elle existait deja (rejeu).
   */
  boolean reserveNew(String key, UUID ownerId);
}
