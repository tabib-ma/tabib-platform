package com.teleconsult.appointment.domain.port;

import java.util.UUID;

/**
 * Journalise les lectures des rendez-vous (donnee de sante). Trace qui a consulte quoi, pour
 * repondre aux exigences d'auditabilite. L'ecriture de l'audit ne doit jamais faire echouer la
 * lecture elle-meme.
 */
public interface ReadAuditPort {

  /** Consultation du detail d'un rendez-vous (expose le motif). */
  void recordDetailRead(UUID actorId, UUID appointmentId, boolean asAdmin);

  /** Consultation de la liste de ses rendez-vous. */
  void recordListRead(UUID actorId);
}
