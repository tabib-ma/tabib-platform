package com.teleconsult.assistant.domain.port;

import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.util.List;

/** Propose une spécialité. Jamais appelé pour une urgence. */
public interface AiAssistantPort {

  SpecialtySuggestion suggestSpecialty(String anonymizedQuestion, List<String> allowedCodes);
}
