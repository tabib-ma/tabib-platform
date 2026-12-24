package com.teleconsult.platform.consumer;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Table processed_events (ADR-09). Exige une transaction : le marquage et l'effet sont validés
 * ensemble. Deux traitements simultanés : la clé primaire fait échouer le second, qui est réessayé.
 */
public class JdbcProcessedEventRepository implements ProcessedEventRepository {

  private final JdbcClient jdbc;

  public JdbcProcessedEventRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public boolean exists(UUID eventId) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("handle() exige une transaction active");
    }
    return jdbc.sql("SELECT EXISTS (SELECT 1 FROM processed_events WHERE event_id = ?)")
        .param(eventId)
        .query(Boolean.class)
        .single();
  }

  @Override
  public void markProcessed(UUID eventId) {
    jdbc.sql("INSERT INTO processed_events (event_id) VALUES (?)").param(eventId).update();
  }
}
