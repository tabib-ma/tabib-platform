package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.port.IdempotencyStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Table idempotency_keys. ON CONFLICT DO NOTHING attend la transaction qui tient déjà la clé : un
 * double clic simultané relit donc le rendez-vous validé, et un échec libère la clé.
 */
@Repository
class IdempotencyStoreAdapter implements IdempotencyStore {

  private final JdbcClient jdbc;

  IdempotencyStoreAdapter(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<UUID> reserve(UUID key, UUID patientId, UUID appointmentId) {
    int inserted =
        jdbc.sql(
                "INSERT INTO idempotency_keys (patient_id, idempotency_key, appointment_id)"
                    + " VALUES (?, ?, ?) ON CONFLICT DO NOTHING")
            .param(patientId)
            .param(key)
            .param(appointmentId)
            .update();
    if (inserted == 1) {
      return Optional.empty();
    }
    return jdbc.sql(
            "SELECT appointment_id FROM idempotency_keys"
                + " WHERE patient_id = ? AND idempotency_key = ?")
        .param(patientId)
        .param(key)
        .query(UUID.class)
        .optional();
  }
}
