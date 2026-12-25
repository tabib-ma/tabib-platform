package com.teleconsult.assistant.infrastructure.ai;

import java.util.regex.Pattern;

/**
 * Retire d'un texte les noms annoncés, emails, téléphones, dates complètes et longs numéros. Un nom
 * que rien n'annonce (« Karim, 45 ans ») n'est pas reconnu.
 */
final class Anonymizer {

  private static final Pattern EMAIL = Pattern.compile("[^\\s@,;:<>()]+@[^\\s@,;:<>()]+");

  /** Au moins six chiffres, séparés ou non : téléphone, dossier, carte (« AB123456 »). */
  private static final Pattern NUMBER =
      Pattern.compile("(?U)(?:\\b\\p{L}{1,2})?[+(]?\\d(?:[\\s.()-]{0,2}\\d){5,}");

  private static final Pattern DATE = Pattern.compile("(?U)\\b\\d{1,2}/\\d{1,2}/\\d{2,4}\\b");

  /** Mots qui terminent un nom écrit sans majuscules ni ponctuation. */
  private static final String NOT_A_NAME =
      "(?!(?:et|ou|mais|je|j|qui|que|depuis|avec|pour|car|mon|ma|mes|il|elle|un|une|le|la|les|ai|a"
          + "|suis|en|à|au|aux|dans|sur|âgée?|prénom|nom)\\b)";

  private static final String WORD = "\\p{L}[\\p{L}-]*";

  /** « je m'appelle … », « mon nom est … », « nom : … » : jusqu'à trois mots, toute casse. */
  private static final Pattern ANNOUNCED =
      Pattern.compile(
          "(?iU)(\\b(?:s['’ ]?appelle|m['’ ]?appelle|me (?:pré)?nomme|(?:pré)?nom(?: complet)?"
              + "(?: est| c['’]est| ?:))\\s+)"
              + WORD
              + "(?:\\s+"
              + NOT_A_NAME
              + WORD
              + "){0,2}");

  /** « je suis Salma Tazi », « Mme Idrissi » : seuls les mots en Majuscule-minuscules. */
  private static final Pattern CAPITALIZED =
      Pattern.compile(
          "(?U)(\\b(?i:je suis|moi c['’]est|madame|monsieur|mme|mlle|mr|m\\.|docteur|dr\\.?)\\s+)"
              + "\\p{Lu}\\p{Ll}[\\p{L}-]*(?:\\s+\\p{Lu}\\p{Ll}[\\p{L}-]*){0,2}");

  private Anonymizer() {}

  static String anonymize(String text) {
    String clean = EMAIL.matcher(text).replaceAll("[EMAIL]");
    clean = NUMBER.matcher(clean).replaceAll("[NUMÉRO]");
    clean = DATE.matcher(clean).replaceAll("[DATE]");
    clean = ANNOUNCED.matcher(clean).replaceAll("$1[NOM]");
    return CAPITALIZED.matcher(clean).replaceAll("$1[NOM]");
  }
}
