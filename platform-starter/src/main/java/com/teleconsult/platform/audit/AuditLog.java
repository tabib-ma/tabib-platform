package com.teleconsult.platform.audit;

import java.util.UUID;

/** Journal d'audit append-only des accès aux données de santé (doc §11.8). */
public interface AuditLog {

  void recordRead(String resource, UUID resourceId, UUID actorId);

  void recordWrite(String resource, UUID resourceId, UUID actorId);
}
