package com.teleconsult.assistant.infrastructure.doctor;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.DoctorCard;
import com.teleconsult.assistant.domain.port.DoctorSearchPort;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Tient la place de la recherche jusqu'à AS-R2. Contrat : contracts/errors/assistant-errors.json.
 */
@Component
class UnavailableDoctorSearchAdapter implements DoctorSearchPort {

  @Override
  public List<DoctorCard> verifiedDoctors(String specialtyCode, int limit) {
    throw new AssistantException(
        AssistantErrorCode.UNAVAILABLE, "Aucune recherche de médecins configurée.");
  }
}
