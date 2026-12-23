package com.teleconsult.assistant.application.command;

import com.teleconsult.assistant.domain.port.DoctorDirectoryPort;
import com.teleconsult.assistant.domain.port.EmergencyPolicy;
import com.teleconsult.assistant.domain.port.SpecialtyClassifier;
import java.util.List;
import org.springframework.stereotype.Service;

/** Oriente une question : alerte d'urgence sans LLM, sinon specialite et medecins verifies. */
@Service
public class OrientationHandler {

  private static final int MAX_DOCTORS = 5;
  private static final String DEFAULT_CODE = "GENERAL_MEDICINE";

  private final EmergencyPolicy emergencyPolicy;
  private final SpecialtyClassifier classifier;
  private final DoctorDirectoryPort doctorDirectory;

  public OrientationHandler(
      EmergencyPolicy emergencyPolicy,
      SpecialtyClassifier classifier,
      DoctorDirectoryPort doctorDirectory) {
    this.emergencyPolicy = emergencyPolicy;
    this.classifier = classifier;
    this.doctorDirectory = doctorDirectory;
  }

  public OrientationResponse orient(OrientationQuery query) {
    if (emergencyPolicy.isEmergency(query.question())) {
      return OrientationResponse.emergencyAlert();
    }
    String code = classifier.classify(query.question());
    String name = nameOf(code);
    String confidence = DEFAULT_CODE.equals(code) ? "LOW" : "MEDIUM";
    String explanation =
        "D'apres votre description, une consultation en "
            + name
            + " semble indiquee. Ceci n'est pas un diagnostic.";
    List<Object> doctors = doctorDirectory.findVerified(code, MAX_DOCTORS);
    return OrientationResponse.suggestion(code, name, confidence, explanation, doctors);
  }

  private static String nameOf(String code) {
    return switch (code) {
      case "CARDIOLOGY" -> "Cardiologie";
      case "DERMATOLOGY" -> "Dermatologie";
      case "PEDIATRICS" -> "Pediatrie";
      case "PSYCHIATRY" -> "Psychiatrie";
      case "GYNECOLOGY" -> "Gynecologie";
      default -> "Medecine generale";
    };
  }
}
