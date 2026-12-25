package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Assemble l'IA : anonymisation, puis LLM compatible OpenAI. Sans configuration, 503. */
@Configuration
class AiAssistantConfig {

  private static final Logger LOG = LoggerFactory.getLogger(AiAssistantConfig.class);

  @Bean
  AiAssistantPort aiAssistant(
      @Value("${tabib.ai.api-key}") String apiKey,
      @Value("${tabib.ai.base-url}") String baseUrl,
      @Value("${tabib.ai.model}") String model,
      @Value("${tabib.assistant.timeout:30s}") Duration timeout) {
    List<String> missing =
        Stream.of(
                Map.entry("TABIB_AI_API_KEY", apiKey),
                Map.entry("TABIB_AI_BASE_URL", baseUrl),
                Map.entry("TABIB_AI_MODEL", model))
            .filter(variable -> variable.getValue().isBlank())
            .map(Map.Entry::getKey)
            .toList();
    if (!missing.isEmpty()) {
      // Sans ce contrôle, Spring AI enverrait la question à l'adresse et au modèle par défaut.
      LOG.warn("Assistant indisponible, variables à renseigner dans .env : {}", missing);
      return (question, codes) -> {
        throw new AssistantException(
            AssistantErrorCode.UNAVAILABLE, "Variables absentes de .env : " + missing);
      };
    }
    OpenAiChatOptions options =
        OpenAiChatOptions.builder()
            .apiKey(apiKey)
            .baseUrl(baseUrl)
            .model(model)
            .timeout(timeout)
            .maxRetries(0) // un nouvel essai dépasserait le délai promis
            .build();
    ChatClient chat = ChatClient.create(OpenAiChatModel.builder().options(options).build());
    return new AnonymizingAiAssistant(new SpringAiAssistantAdapter(chat));
  }
}
