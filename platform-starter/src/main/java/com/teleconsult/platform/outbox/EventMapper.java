package com.teleconsult.platform.outbox;

/**
 * Traduit un événement de domaine vers son contrat (Strategy). Contrat :
 * contracts/asyncapi/tabib-events.yaml. Le payload ne contient jamais de donnée de santé.
 *
 * @param <E> type de l'événement de domaine
 */
public interface EventMapper<E> {

  /** Topic Kafka, par exemple {@code appointment-events}. */
  String topic(E event);

  String eventType(E event);

  /** Identifiant de l'agrégat, utilisé comme clé Kafka. */
  String aggregateId(E event);

  Object payload(E event);

  default int eventVersion(E event) {
    return 1;
  }
}
