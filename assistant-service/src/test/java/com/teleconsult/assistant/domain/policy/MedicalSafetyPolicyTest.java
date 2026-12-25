package com.teleconsult.assistant.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.assistant.domain.model.EmergencyAlert;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** L'urgence est détectée par mots-clés, avant toute IA (docs/design/assistant-service.md). */
class MedicalSafetyPolicyTest {

  private final MedicalSafetyPolicy policy = new MedicalSafetyPolicy();

  @ParameterizedTest
  @MethodSource("com.teleconsult.assistant.EmergencyQuestions#emergencies")
  void chaqueMotCleDeclencheLAlerte(String question) {
    Optional<EmergencyAlert> alert = policy.screen(question);

    assertThat(alert).isPresent();
    assertThat(alert.get().emergencyNumber()).isEqualTo("141");
    assertThat(alert.get().message()).isNotBlank().hasSizeLessThanOrEqualTo(300);
  }

  @ParameterizedTest
  @MethodSource("com.teleconsult.assistant.EmergencyQuestions#ordinary")
  void uneQuestionBanaleNeDeclenchePasLAlerte(String question) {
    assertThat(policy.screen(question)).isEmpty();
  }
}
