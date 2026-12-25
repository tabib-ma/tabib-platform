package com.teleconsult.assistant.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** La réponse de l'IA est filtrée : spécialité active, aucun diagnostic, taille du contrat. */
class MedicalSafetySanitizeTest {

  private static final List<String> ACTIVE = List.of("CARDIOLOGY", "GENERAL_MEDICINE");
  private static final String SAFE =
      "Ce motif relève du dermatologue. Un avis peut être utile. Cela suggère une prise en charge.";

  private final MedicalSafetyPolicy policy = new MedicalSafetyPolicy();

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "cardiology", "DENTISTRY", "CARDIOLOGY; DROP"})
  void unCodeHorsDesSpecialitesActivesDevientMedecineGenerale(String code) {
    SpecialtySuggestion safe =
        policy.sanitize(new SpecialtySuggestion(code, Confidence.HIGH, "Voir un dentiste"), ACTIVE);

    assertThat(safe.specialtyCode()).isEqualTo("GENERAL_MEDICINE");
    assertThat(safe.confidence()).isEqualTo(Confidence.LOW);
    assertThat(safe.explanation()).isNotBlank().doesNotContain("dentiste");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Ces palpitations indiquent un problème cardiaque potentiel.", "Vous avez une angine.",
        "Vous avez probablement la grippe !", "Vous souffrez d'hypertension.",
        "Il s’agit d’une arythmie.", "C'est sûrement un zona.",
        "Mon diagnostic : migraine.", "Vos symptômes évoquent une infection.",
        "Cela peut indiquer un problème cardiaque.", "Elles sont dues à une inflammation.",
        "Cela pourrait bien être le signe d'un trouble."
      })
  void unDiagnosticOuUneCausePossibleEstRetire(String diagnosis) {
    assertThat(explanationOf(SAFE)).isEqualTo(SAFE);
    assertThat(explanationOf(SAFE + " " + diagnosis)).isEqualTo(SAFE);
    assertThat(explanationOf(diagnosis)).isNotBlank().doesNotContain(diagnosis);
  }

  @Test
  void uneExplicationTropLongueEstCoupeeALaTailleDuContrat() {
    String cut = explanationOf("é😀".repeat(400));

    assertThat(cut.codePointCount(0, cut.length())).isEqualTo(600);
  }

  private String explanationOf(String explanation) {
    return policy
        .sanitize(new SpecialtySuggestion("CARDIOLOGY", Confidence.MEDIUM, explanation), ACTIVE)
        .explanation();
  }
}
