package com.teleconsult.assistant.domain.policy;

import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.EmergencyAlert;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
  private static final String NEUTRAL_EXPLANATION =
      "Cette spécialité correspond le mieux à votre question.";

  /** Taille de l'explication dans contracts/http/assistant/orientation-response.schema.json. */
  private static final int MAX_EXPLANATION = 600;

  private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");

  /** Diagnostic ou cause possible, sur le texte normalisé par EmergencyKeywords. */
  private static final Pattern DIAGNOSIS =
      Pattern.compile(
          "\\b(?:diagnosti\\w*|vous souffrez|(?:etes|etre) atteinte?s?"
              + "|(?:vous (?:avez|auriez|faites|presentez)|il s agit|c est|ce serait)"
              + "(?: (?:probablement|surement|certainement|sans doute|peut etre))?"
              + " (?:un|une|le|la|l|les|du|des|de la|de l|d un|d une)"
              + "|(?:peu(?:t|vent)|pourrai(?:t|ent)) (?:\\w+ )?(?:indiquer|evoquer|suggerer|signaler"
              + "|reveler|traduire|cacher|venir|etre (?:un|une|le|la|l|d|du|due?s?|causee?s?))"
              + "|(?:indiqu|evoqu|sugger|revel)e(?:nt)? (?:un|une|des|le|la|l) (?!avis|prise|consult"
              + "|exam|evalu|suivi|besoin)\\w+|(?:due?s?|causee?s?|provoquee?s?) (?:a|au|aux|par))\\b");

  public Optional<EmergencyAlert> screen(String question) {
    return EmergencyKeywords.matches(question)
        ? Optional.of(new EmergencyAlert(EMERGENCY_MESSAGE, EMERGENCY_NUMBER))
        : Optional.empty();
  }

  /**
   * Hors des spécialités actives : médecine générale. Diagnostics et causes possibles sont retirés.
   */
  public SpecialtySuggestion sanitize(SpecialtySuggestion suggestion, List<String> activeCodes) {
    String code = suggestion.specialtyCode();
    if (code == null || !activeCodes.contains(code)) {
      return new SpecialtySuggestion(FALLBACK_CODE, Confidence.LOW, FALLBACK_EXPLANATION);
    }
    String safe =
        SENTENCE_END
            .splitAsStream(suggestion.explanation())
            .filter(sentence -> !DIAGNOSIS.matcher(EmergencyKeywords.normalize(sentence)).find())
            .collect(Collectors.joining(" "));
    String kept = safe.isBlank() ? NEUTRAL_EXPLANATION : safe;
    int length = Math.min(MAX_EXPLANATION, kept.codePointCount(0, kept.length()));
    String explanation = kept.substring(0, kept.offsetByCodePoints(0, length));
    return new SpecialtySuggestion(code, suggestion.confidence(), explanation);
  }
}
