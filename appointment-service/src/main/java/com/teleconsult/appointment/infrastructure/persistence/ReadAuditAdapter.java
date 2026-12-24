package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.port.ReadAuditPort;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Journalise les lectures dans une transaction dédiée, ouverte et validée par
 * ReadAuditJpaRepository.save : la trace est écrite même lorsque la lecture s'exécute en
 * transaction readOnly, et son échec est journalisé sans jamais atteindre la lecture.
 */
@Component
class ReadAuditAdapter implements ReadAuditPort {

  private static final Logger LOG = LoggerFactory.getLogger(ReadAuditAdapter.class);

  private final ReadAuditJpaRepository repository;
  private final Clock clock;

  ReadAuditAdapter(ReadAuditJpaRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  @Override
  public void recordDetailRead(UUID actorId, UUID appointmentId, boolean asAdmin) {
    save(actorId, appointmentId, "DETAIL", asAdmin);
  }

  @Override
  public void recordListRead(UUID actorId) {
    save(actorId, null, "LIST", false);
  }

  private void save(UUID actorId, UUID appointmentId, String action, boolean asAdmin) {
    try {
      repository.save(
          new ReadAuditJpaEntity(
              UUID.randomUUID(), actorId, appointmentId, action, asAdmin, clock.instant()));
    } catch (RuntimeException failure) {
      // Le type seulement : le message SQL recopie la ligne refusée, donc qui a consulté quoi.
      LOG.error("Audit de lecture {} non écrit : {}", action, failure.getClass().getSimpleName());
    }
  }
}
