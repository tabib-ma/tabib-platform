package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.port.EmergencyPolicy;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Detection d'urgence par mots-cles (approche conservatrice, aucun appel externe). */
@Component
class KeywordEmergencyPolicy implements EmergencyPolicy {

  private static final String RED_FLAGS =
      "douleur thoracique,thorax,avc,paralysie,saigne,hemorragie,suicide,"
          + "respirer,etouffe,inconscient,convulsion,overdose,malaise grave";

  @Override
  public boolean isEmergency(String question) {
    if (question == null) {
      return false;
    }
    String normalized = question.toLowerCase(Locale.ROOT);
    for (String flag : RED_FLAGS.split(",")) {
      if (normalized.contains(flag)) {
        return true;
      }
    }
    return false;
  }
}
