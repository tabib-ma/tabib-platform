package com.teleconsult.assistant.domain.model;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import java.util.List;

/**
 * Spécialité proposée, sans diagnostic. Les médecins viennent de DoctorSearchPort, jamais de l'IA.
 */
public record SpecialtySuggestion(
    String specialtyCode, Confidence confidence, String explanation, List<DoctorCard> doctors)
    implements OrientationOutcome {

  public SpecialtySuggestion {
    if (confidence == null || explanation == null || explanation.isBlank()) {
      throw new AssistantException(AssistantErrorCode.UNAVAILABLE, "Réponse de l'IA incomplète.");
    }
    doctors = List.copyOf(doctors);
  }

  /** Suggestion telle que l'IA la rend, avant la recherche des médecins. */
  public SpecialtySuggestion(String specialtyCode, Confidence confidence, String explanation) {
    this(specialtyCode, confidence, explanation, List.of());
  }

  public SpecialtySuggestion withDoctors(List<DoctorCard> found) {
    return new SpecialtySuggestion(specialtyCode, confidence, explanation, found);
  }
}
