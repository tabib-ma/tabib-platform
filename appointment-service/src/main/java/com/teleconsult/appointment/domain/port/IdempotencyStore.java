package com.teleconsult.appointment.domain.port;

import java.util.Optional;
import java.util.UUID;

/** Registre des clés d'idempotence : une clé désigne un seul rendez-vous par patient. */
public interface IdempotencyStore {

  /**
   * Réserve la clé pour ce rendez-vous, dans la transaction de la réservation. Si la même clé est
   * en cours de réservation, attend la fin de l'autre transaction.
   *
   * @return vide si la clé est nouvelle, sinon le rendez-vous qu'elle désigne déjà.
   */
  Optional<UUID> reserve(UUID key, UUID patientId, UUID appointmentId);
}
