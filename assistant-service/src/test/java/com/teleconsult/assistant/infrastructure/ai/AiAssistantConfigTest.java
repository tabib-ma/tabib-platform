package com.teleconsult.assistant.infrastructure.ai;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Une seule variable absente suffit : aucun LLM n'est construit, et l'erreur la nomme. */
class AiAssistantConfigTest {

  @ParameterizedTest
  @CsvSource({
    "'',url,modele,TABIB_AI_API_KEY",
    "cle,' ',modele,TABIB_AI_BASE_URL",
    "cle,url,'',TABIB_AI_MODEL"
  })
  void uneVariableAbsenteEstNommeeSansAfficherLesAutres(
      String key, String url, String model, String missing) {
    AiAssistantPort ai =
        new AiAssistantConfig().aiAssistant(key, url, model, Duration.ofSeconds(1));

    assertThatThrownBy(() -> ai.suggestSpecialty("J'ai mal au dos", List.of()))
        .isInstanceOf(AssistantException.class)
        .hasMessageContaining("[" + missing + "]")
        .hasMessageNotContainingAny("cle", "url", "modele");
  }
}
