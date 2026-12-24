package com.teleconsult.assistant;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Questions fictives d'AS-R1. Longueurs conformes à
 * contracts/http/assistant/orientation-request.schema.json (10 à 1000 caractères).
 */
public final class EmergencyQuestions {

  private static final List<String> KEYWORDS =
      List.of(
          "douleur thoracique",
          "difficulté à respirer",
          "perte de connaissance",
          "saignement abondant",
          "idées suicidaires",
          "paralysie soudaine",
          "convulsions",
          "hémorragie",
          "il s'étouffe",
          "mon bébé ne respire plus",
          "je n'arrive plus à respirer",
          "douleur dans la poitrine",
          "mal à la poitrine",
          "j'ai du mal à respirer",
          "il ne respire plus",
          "il a perdu connaissance",
          "il s'est évanoui",
          "il saigne beaucoup",
          "envie de mourir",
          "je veux me suicider",
          "crise cardiaque",
          "infarctus",
          "avc",
          "surdose");

  private static final List<String> ORDINARY =
      List.of(
          "J'ai des palpitations quand je monte les escaliers.",
          "Je voudrais renouveler mes lunettes, qui consulter ?",
          "J'ai mal au genou depuis deux semaines.",
          "Je cherche un médecin pour une tache sur la peau.",
          "Quel spécialiste consulter pour un bilan du sommeil ?",
          "J'ai le nez bouché mais je respire bien.",
          "Mon enfant doit faire son vaccin de rappel.",
          // « avc » au début, au milieu et à la fin d'un mot (noms fictifs) : pas une urgence.
          "Je voudrais renouveler mon traitement Avcorine.",
          "Je voudrais renouveler mon traitement Navcoril.",
          "Je voudrais renouveler mon traitement Dermavc.");

  private EmergencyQuestions() {}

  /** Chaque mot-clé avec et sans accents, en majuscules, avec apostrophe droite et courbe. */
  public static Stream<String> emergencies() {
    return KEYWORDS.stream()
        .flatMap(EmergencyQuestions::variants)
        .map(variant -> "Bonjour, " + variant + ", que faire ?");
  }

  public static Stream<String> ordinary() {
    return ORDINARY.stream();
  }

  private static Stream<String> variants(String keyword) {
    return Stream.of(keyword, withoutAccents(keyword))
        .flatMap(text -> Stream.of(text, text.toUpperCase(Locale.ROOT)))
        .flatMap(text -> Stream.of(text, text.replace('\'', '\u2019')))
        .distinct();
  }

  private static String withoutAccents(String text) {
    return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
  }
}
