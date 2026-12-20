package com.teleconsult.platform.consumer;

import com.teleconsult.platform.events.EventEnvelope;

/**
 * Squelette de tout consommateur Kafka (Template Method, ADR-09) : ignore un doublon, traite, puis
 * marque l'événement comme traité. L'implémentation appelle {@link #handle} dans une transaction
 * qui englobe le traitement et le marquage.
 *
 * @param <T> type du payload
 */
public abstract class IdempotentEventHandler<T> {

  private final ProcessedEventRepository processed;

  protected IdempotentEventHandler(ProcessedEventRepository processed) {
    this.processed = processed;
  }

  /** Traite l'événement une seule fois. */
  public final void handle(EventEnvelope<T> envelope) {
    if (processed.exists(envelope.eventId())) {
      return;
    }
    doHandle(envelope);
    processed.markProcessed(envelope.eventId());
  }

  /** Étape propre à chaque service. */
  protected abstract void doHandle(EventEnvelope<T> envelope);
}
