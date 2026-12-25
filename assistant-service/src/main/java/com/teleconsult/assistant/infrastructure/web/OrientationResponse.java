package com.teleconsult.assistant.infrastructure.web;

import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.DoctorCard;
import com.teleconsult.assistant.domain.model.EmergencyAlert;
import com.teleconsult.assistant.domain.model.OrientationOutcome;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.util.List;

/** Contrat : contracts/http/assistant/orientation-response.schema.json (oneOf). */
public sealed interface OrientationResponse {

  String DISCLAIMER = "Cette orientation n'est pas un avis médical.";

  static OrientationResponse from(OrientationOutcome outcome) {
    return switch (outcome) {
      case EmergencyAlert alert ->
          new Emergency(true, alert.message(), alert.emergencyNumber(), DISCLAIMER);
      case SpecialtySuggestion found ->
          new Suggestion(
              false,
              specialtyOf(found),
              found.confidence(),
              found.explanation(),
              found.doctors(),
              DISCLAIMER);
    };
  }

  /** Le nom vient des médecins trouvés ; sans médecin, le code en tient lieu. */
  private static DoctorCard.Specialty specialtyOf(SpecialtySuggestion found) {
    return found.doctors().stream()
        .flatMap(doctor -> doctor.specialties().stream())
        .filter(specialty -> specialty.code().equals(found.specialtyCode()))
        .findFirst()
        .orElseGet(() -> new DoctorCard.Specialty(found.specialtyCode(), found.specialtyCode()));
  }

  /** Variante « urgence ». */
  record Emergency(boolean emergency, String message, String emergencyNumber, String disclaimer)
      implements OrientationResponse {}

  /** Variante « suggestion ». */
  record Suggestion(
      boolean emergency,
      DoctorCard.Specialty specialty,
      Confidence confidence,
      String explanation,
      List<DoctorCard> doctors,
      String disclaimer)
      implements OrientationResponse {

    /** Spring journalise le corps écrit au niveau DEBUG : l'explication ne doit pas y paraître. */
    @Override
    public String toString() {
      return "Suggestion[masquée]";
    }
  }
}
