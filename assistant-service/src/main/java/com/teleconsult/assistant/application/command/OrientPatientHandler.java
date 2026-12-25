package com.teleconsult.assistant.application.command;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.DoctorCard;
import com.teleconsult.assistant.domain.model.EmergencyAlert;
import com.teleconsult.assistant.domain.model.OrientationOutcome;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import com.teleconsult.assistant.domain.policy.MedicalSafetyPolicy;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import com.teleconsult.assistant.domain.port.DoctorSearchPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Oriente un patient : l'urgence d'abord, l'IA ensuite. La question n'est ni gardée ni journalisée.
 */
@Service
public class OrientPatientHandler {

  /** Bornes de contracts/http/assistant/orientation-request.schema.json. */
  private static final int MIN_LENGTH = 10;

  private static final int MAX_LENGTH = 1000;

  /** Nombre maximal de médecins dans contracts/http/assistant/orientation-response.schema.json. */
  private static final int MAX_DOCTORS = 5;

  private final MedicalSafetyPolicy safety = new MedicalSafetyPolicy();
  private final AiAssistantPort ai;
  private final DoctorSearchPort doctors;

  public OrientPatientHandler(AiAssistantPort ai, DoctorSearchPort doctors) {
    this.ai = ai;
    this.doctors = doctors;
  }

  public OrientationOutcome handle(UUID patientId, String question) {
    requireValid(question);
    Optional<EmergencyAlert> alert = safety.screen(question);
    if (alert.isPresent()) {
      return alert.get();
    }
    List<String> codes =
        doctors.activeSpecialties().stream().map(DoctorCard.Specialty::code).toList();
    SpecialtySuggestion suggestion = safety.sanitize(ai.suggestSpecialty(question, codes), codes);
    return suggestion.withDoctors(doctors.verifiedDoctors(suggestion.specialtyCode(), MAX_DOCTORS));
  }

  private static void requireValid(String question) {
    // JSON Schema compte les caractères Unicode, pas les unités UTF-16.
    int length = question == null ? 0 : question.codePointCount(0, question.length());
    if (length < MIN_LENGTH || length > MAX_LENGTH || question.isBlank()) {
      throw new AssistantException(
          AssistantErrorCode.QUESTION_INVALID,
          "La question doit contenir entre 10 et 1000 caractères.");
    }
  }
}
