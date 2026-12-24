package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import java.util.List;
import org.springframework.stereotype.Component;

/** Tient la place de l'IA jusqu'à AS-R2. Contrat : contracts/errors/assistant-errors.json. */
@Component
class UnavailableAiAssistantAdapter implements AiAssistantPort {

  @Override
  public SpecialtySuggestion suggestSpecialty(
      String anonymizedQuestion, List<String> allowedCodes) {
    throw new AssistantException(AssistantErrorCode.UNAVAILABLE, "Aucune IA configurée.");
  }
}
