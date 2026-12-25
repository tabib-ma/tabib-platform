package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import java.util.List;

/** Décorateur : l'IA ne reçoit que le texte anonymisé. */
final class AnonymizingAiAssistant implements AiAssistantPort {

  private final AiAssistantPort next;

  AnonymizingAiAssistant(AiAssistantPort next) {
    this.next = next;
  }

  @Override
  public SpecialtySuggestion suggestSpecialty(String question, List<String> allowedCodes) {
    return next.suggestSpecialty(Anonymizer.anonymize(question), allowedCodes);
  }
}
