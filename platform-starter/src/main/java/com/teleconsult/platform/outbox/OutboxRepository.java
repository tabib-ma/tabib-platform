package com.teleconsult.platform.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Accès à la table outbox (ADR-08). JDBC : partage la transaction JPA du service appelant. */
public class OutboxRepository {

  /** Clé du verrou consultatif PostgreSQL ; chaque service a sa base, donc son propre verrou. */
  private static final long RELAY_LOCK = 7_262_001L;

  private final JdbcClient jdbc;

  public OutboxRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void insert(OutboxRecord row) {
    jdbc.sql(
            """
            INSERT INTO outbox (id, topic, message_key, payload, created_at)
            VALUES (?, ?, ?, ?, ?)
            """)
        .params(row.id(), row.topic(), row.key(), row.json(), Timestamp.from(row.createdAt()))
        .update();
  }

  /** Réserve le relais à une seule instance jusqu'à la fin de la transaction. */
  public boolean tryLockRelay() {
    return jdbc.sql("SELECT pg_try_advisory_xact_lock(?)")
        .param(RELAY_LOCK)
        .query(Boolean.class)
        .single();
  }

  /** Événements en attente, dans l'ordre d'enregistrement. */
  public List<OutboxRecord> findPending(int limit) {
    return jdbc.sql(
            """
            SELECT id, topic, message_key, payload, created_at FROM outbox
            WHERE sent_at IS NULL ORDER BY seq LIMIT ?
            """)
        .param(limit)
        .query((rs, n) ->
            new OutboxRecord(
                rs.getObject("id", UUID.class),
                rs.getString("topic"),
                rs.getString("message_key"),
                rs.getString("payload"),
                rs.getTimestamp("created_at").toInstant(),
                null))
        .list();
  }

  public void markSent(UUID id, Instant sentAt) {
    jdbc.sql("UPDATE outbox SET sent_at = ? WHERE id = ?")
        .params(Timestamp.from(sentAt), id)
        .update();
  }
}
