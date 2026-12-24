package com.teleconsult.assistant.infrastructure.web;

/** Contrat : contracts/http/assistant/orientation-request.schema.json. */
public record OrientationRequest(String question) {

  /** Spring journalise le corps lu au niveau DEBUG : la question ne doit pas y paraître. */
  @Override
  public String toString() {
    return "OrientationRequest[question masquée]";
  }
}
