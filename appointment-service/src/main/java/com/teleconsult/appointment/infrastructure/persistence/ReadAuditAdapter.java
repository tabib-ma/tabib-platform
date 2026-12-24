package com.teleconsult.appointment.infrastructure.persistence;

import com.teleconsult.appointment.domain.port.ReadAuditPort;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Journalise les lectures dans une transaction dédiée, ouverte et validée par
 * ReadAuditJpaRepository.save. Un échec n'atteint jamais la lecture : la trace attend en mémoire,
 * puis est réécrite avec sa date d'origine dès que la base l'accepte.
 */
@Component
class ReadAuditAdapter implements ReadAuditPort {

  private static final Logger LOG = LoggerFactory.getLogger(ReadAuditAdapter.class);

  /** Borne la mémoire prise par une longue panne. */
  private static final int MAX_PENDING = 10_000;

  private final Queue<ReadAuditJpaEntity> pending = new LinkedBlockingQueue<>(MAX_PENDING);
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

  /** Réécrit les traces en attente ; s'arrête au premier échec, la base n'étant pas rétablie. */
  @Scheduled(fixedDelayString = "${tabib.appointment.read-audit-retry-ms:10000}")
  void retryPending() {
    int written = 0;
    while (!pending.isEmpty() && write(pending.poll())) {
      written++;
    }
    if (written > 0) {
      LOG.info("{} trace(s) d'audit de lecture rattrapée(s)", written);
    }
  }

  @PreDestroy
  void reportLost() {
    if (!pending.isEmpty()) {
      LOG.error("{} trace(s) d'audit de lecture perdue(s) à l'arrêt", pending.size());
    }
  }

  private void save(UUID actorId, UUID appointmentId, String action, boolean asAdmin) {
    write(
        new ReadAuditJpaEntity(
            UUID.randomUUID(), actorId, appointmentId, action, asAdmin, clock.instant()));
  }

  private boolean write(ReadAuditJpaEntity trace) {
    try {
      repository.save(trace);
      return true;
    } catch (RuntimeException failure) {
      // Le type seulement : ni lecteur ni rendez-vous dans les journaux.
      String cause = failure.getClass().getSimpleName();
      if (pending.offer(trace)) {
        LOG.error("Audit de lecture non écrit ({}) : {} en attente", cause, pending.size());
      } else {
        LOG.error("Audit de lecture perdu ({}) : trop de traces en attente", cause);
      }
      return false;
    }
  }
}
