package com.teleconsult.assistant.domain.policy;

import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.EmergencyAlert;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.util.Optional;
import java.util.regex.Pattern;

/** Garde-fous : l'urgence avant l'IA (screen), la réponse de l'IA après (sanitize). */
public final class MedicalSafetyPolicy {

  /** SAMU au Maroc, fixé par contracts/http/assistant/orientation-response.schema.json. */
  private static final String EMERGENCY_NUMBER = "141";

  private static final String EMERGENCY_MESSAGE =
      "Vos mots peuvent décrire une urgence. Appelez immédiatement le SAMU au 141"
          + " ou rendez-vous aux urgences les plus proches.";

  private static final String FALLBACK_CODE = "GENERAL_MEDICINE";
  private static final String FALLBACK_EXPLANATION =
      "Un médecin généraliste peut vous orienter vers le bon spécialiste.";
  private static final Pattern SPECIALTY_CODE = Pattern.compile("[A-Z]+(_[A-Z]+)*");

  public Optional<EmergencyAlert> screen(String question) {
    return EmergencyKeywords.matches(question)
        ? Optional.of(new EmergencyAlert(EMERGENCY_MESSAGE, EMERGENCY_NUMBER))
        : Optional.empty();
  }

  /** Un code hors du format du contrat est remplacé par la médecine générale. */
  public SpecialtySuggestion sanitize(SpecialtySuggestion suggestion) {
    String code = suggestion.specialtyCode();
    return code != null && SPECIALTY_CODE.matcher(code).matches()
        ? suggestion
        : new SpecialtySuggestion(FALLBACK_CODE, Confidence.LOW, FALLBACK_EXPLANATION);
  }
}
