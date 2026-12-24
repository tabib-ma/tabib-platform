package com.teleconsult.assistant.domain.policy;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Mots-clés d'urgence en français. La question est comparée sans accents, majuscules ni
 * ponctuation. Au moindre doute l'alerte part : une fausse alerte coûte moins qu'une urgence
 * manquée.
 */
final class EmergencyKeywords {

  private static final Pattern MARKS = Pattern.compile("\\p{M}+");
  private static final Pattern SEPARATORS = Pattern.compile("[^a-z0-9]+");

  /** Expressions sur le texte normalisé ; \b évite de reconnaître « avc » dans un autre mot. */
  private static final Pattern EMERGENCY =
      Pattern.compile(
          "\\b(?:"
              + String.join(
                  "|",
                  // cœur et cerveau
                  "douleurs? (?:\\w+ ){0,3}(?:thora\\w*|poitrine)",
                  "mal (?:dans |a )?(?:la |ma |sa )?poitrine",
                  "(?:crises?|arrets?) cardiaques?",
                  "infarctus",
                  "avc",
                  "a v c",
                  "accident vasculaire cerebral",
                  "paralys\\w*",
                  "convuls\\w*",
                  // respiration
                  "difficultes? (?:\\w+ ){0,2}respir\\w*",
                  "mal a (?:\\w+ )?respirer",
                  "respir\\w* (?:plus|pas)",
                  "(?:plus|pas) (?:\\w+ ){0,3}respirer",
                  "etouff\\w*",
                  // conscience
                  "per(?:te|d|ds|du|dre) (?:de )?connaissance",
                  "evanoui\\w*",
                  "inconscient\\w*",
                  // saignement
                  "saign\\w* (?:\\w+ ){0,2}(?:abond\\w*|beaucoup)",
                  "hemorragi\\w*",
                  // suicide et intoxication
                  "suicid\\w*",
                  "me tuer",
                  "(?:envie de|veux|veut) mourir",
                  "surdoses?",
                  "overdoses?")
              + ")\\b");

  private EmergencyKeywords() {}

  static boolean matches(String question) {
    return EMERGENCY.matcher(normalize(question)).find();
  }

  private static String normalize(String text) {
    String decomposed = Normalizer.normalize(text, Normalizer.Form.NFKD);
    String plain = MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    return SEPARATORS.matcher(plain).replaceAll(" ");
  }
}
