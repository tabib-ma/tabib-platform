package com.teleconsult.assistant.application.command;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Reponse d'orientation : soit une alerte d'urgence, soit une specialite proposee. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OrientationResponse(
    boolean emergency,
    String message,
    String emergencyNumber,
    Specialty specialty,
    String confidence,
    String explanation,
    List<Object> doctors,
    String disclaimer) {

  public static final String DISCLAIMER = "Cette orientation n'est pas un avis médical.";

  public record Specialty(String code, String name) {}

  public static OrientationResponse emergencyAlert() {
    return new OrientationResponse(
        true,
        "Vos symptomes peuvent relever d'une urgence. Appelez le 141 (SAMU).",
        "141",
        null,
        null,
        null,
        null,
        DISCLAIMER);
  }

  public static OrientationResponse suggestion(
      String code, String name, String confidence, String explanation, List<Object> doctors) {
    return new OrientationResponse(
        false, null, null, new Specialty(code, name), confidence, explanation, doctors, DISCLAIMER);
  }
}
