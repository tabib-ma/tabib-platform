package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.port.ReadAuditPort;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Journalise les lectures dans une transaction dediee (REQUIRES_NEW) : la trace est ecrite meme
 * lorsque la lecture s'execute en transaction readOnly, et son echec eventuel n'annule pas la
 * lecture.
 */
@Component
class ReadAuditAdapter implements ReadAuditPort {

  private final ReadAuditJpaRepository repository;
  private final Clock clock;

  ReadAuditAdapter(ReadAuditJpaRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordDetailRead(UUID actorId, UUID appointmentId, boolean asAdmin) {
    save(actorId, appointmentId, "DETAIL", asAdmin);
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordListRead(UUID actorId) {
    save(actorId, null, "LIST", false);
  }

  private void save(UUID actorId, UUID appointmentId, String action, boolean asAdmin) {
    repository.save(
        new ReadAuditJpaEntity(
            UUID.randomUUID(), actorId, appointmentId, action, asAdmin, clock.instant()));
  }
}
