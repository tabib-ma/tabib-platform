package com.teleconsult.appointment.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Entree du journal d'audit des lectures ; confinee a l'adaptateur (onion). */
@Entity
@Table(name = "appointment_read_audit")
class ReadAuditJpaEntity {

  @Id private UUID id;

  @Column(name = "actor_id", nullable = false)
  private UUID actorId;

  @Column(name = "appointment_id")
  private UUID appointmentId;

  @Column(nullable = false, length = 16)
  private String action;

  @Column(name = "as_admin", nullable = false)
  private boolean asAdmin;

  @Column(name = "read_at", nullable = false)
  private Instant readAt;

  protected ReadAuditJpaEntity() {}

  ReadAuditJpaEntity(
      UUID id, UUID actorId, UUID appointmentId, String action, boolean asAdmin, Instant readAt) {
    this.id = id;
    this.actorId = actorId;
    this.appointmentId = appointmentId;
    this.action = action;
    this.asAdmin = asAdmin;
    this.readAt = readAt;
  }
}
