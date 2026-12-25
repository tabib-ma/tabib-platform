package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import tools.jackson.databind.json.JsonMapper;

/** Demande une spécialité au LLM. Contrat : contracts/errors/assistant-errors.json. */
final class SpringAiAssistantAdapter implements AiAssistantPort {

  private static final JsonMapper JSON = new JsonMapper();

  private final ChatClient chat;

  SpringAiAssistantAdapter(ChatClient chat) {
    this.chat = chat;
  }

  @Override
  public SpecialtySuggestion suggestSpecialty(
      String anonymizedQuestion, List<String> allowedCodes) {
    // Messages déjà construits : Spring AI n'y cherche pas de variables de gabarit.
    Prompt prompt =
        new Prompt(
            List.of(
                new SystemMessage(PromptTemplates.orientation(allowedCodes)),
                new UserMessage(anonymizedQuestion)));
    try {
      return read(chat.prompt(prompt).call().content());
    } catch (RuntimeException ex) {
      // Le message et la cause peuvent citer la réponse brute : seul le type est gardé.
      throw new AssistantException(
          AssistantErrorCode.UNAVAILABLE,
          "LLM en échec ou réponse illisible (" + ex.getClass().getSimpleName() + ").");
    }
  }

  /** Lit l'objet JSON, même entouré de texte. */
  private static SpecialtySuggestion read(String content) {
    int start = content == null ? -1 : content.indexOf('{');
    int end = content == null ? -1 : content.lastIndexOf('}');
    if (start < 0 || end < start) {
      throw new AssistantException(AssistantErrorCode.UNAVAILABLE, "Réponse sans JSON.");
    }
    Answer answer = JSON.readValue(content.substring(start, end + 1), Answer.class);
    return new SpecialtySuggestion(
        answer.specialtyCode(), answer.confidence(), answer.explanation());
  }

  private record Answer(String specialtyCode, Confidence confidence, String explanation) {}
}
