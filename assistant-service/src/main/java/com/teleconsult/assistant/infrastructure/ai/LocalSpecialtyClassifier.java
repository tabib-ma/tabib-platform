package com.teleconsult.assistant.infrastructure.ai;

import com.teleconsult.assistant.domain.port.SpecialtyClassifier;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Classifieur local par mots-cles (strategie par defaut ; une variante cloud pourra s'ajouter). */
@Component
class LocalSpecialtyClassifier implements SpecialtyClassifier {

  @Override
  public String classify(String question) {
    String text = question == null ? "" : question.toLowerCase(Locale.ROOT);
    if (containsAny(text, "coeur,cardiaque,tension,palpitation,poitrine")) {
      return "CARDIOLOGY";
    }
    if (containsAny(text, "peau,bouton,acne,eczema,demangeaison,grain de beaute")) {
      return "DERMATOLOGY";
    }
    if (containsAny(text, "enfant,bebe,nourrisson,pediatre")) {
      return "PEDIATRICS";
    }
    if (containsAny(text, "angoisse,anxiete,depression,stress,moral,sommeil")) {
      return "PSYCHIATRY";
    }
    if (containsAny(text, "regles,grossesse,enceinte,gyneco")) {
      return "GYNECOLOGY";
    }
    return "GENERAL_MEDICINE";
  }

  private static boolean containsAny(String text, String csv) {
    for (String token : csv.split(",")) {
      if (text.contains(token)) {
        return true;
      }
    }
    return false;
  }
}
