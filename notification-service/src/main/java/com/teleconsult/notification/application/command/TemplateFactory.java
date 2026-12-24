package com.teleconsult.notification.application.command;

import java.util.List;
import java.util.Optional;

/** Choisit modèle et destinataires. Contrat : contracts/notification/event-mapping.json. */
public record TemplateFactory(List<NotificationPlan> mappings) {

  /** Vide si le contrat ne prévoit aucun email pour ce type d'événement. */
  public Optional<NotificationPlan> planFor(String eventType) {
    return mappings.stream().filter(plan -> plan.eventType().equals(eventType)).findFirst();
  }
}
