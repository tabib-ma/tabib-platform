package com.teleconsult.assistant.infrastructure.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Le LLM ne voit ni nom annoncé, ni email, ni téléphone, ni long numéro. Données fictives. */
class AnonymizerTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "Je m'appelle Karim Alaoui, j'ai mal au genou. | Karim;Alaoui | j'ai mal au genou",
        "je m’appelle karim alaoui et j'ai mal au dos | karim;alaoui | et j'ai mal au dos",
        "JE M'APPELLE KARIM ET JE TOUSSE BEAUCOUP | KARIM | ET JE TOUSSE BEAUCOUP",
        "Mon nom est El Fassi. J'ai des palpitations. | El Fassi | J'ai des palpitations",
        "Nom : Benali, prénom : Zoé, je dors mal | Benali;Zoé | je dors mal",
        "Bonjour, je suis Salma Tazi, une tache sur la peau | Salma;Tazi | une tache sur la peau",
        "Mon fils s'appelle Adam et il tousse | Adam | et il tousse",
        "Mme Idrissi a mal aux yeux | Idrissi | a mal aux yeux",
        "Écrivez à karim.a+sante@exemple.invalid pour mon genou | karim;exemple | pour mon genou",
        "Mal au dos, rappelez le 06 12 34 56 78 svp | 06 12;56 78 | Mal au dos",
        "Mal au dos, rappelez le +212 (0)6-12-34-56-78 svp | 212;12-34;78 | Mal au dos",
        "Mal au dos, rappelez le 0612345678 svp | 0612345678 | Mal au dos",
        "Ma carte est AB123456, j'ai mal au dos | AB123456;123456 | j'ai mal au dos",
        "Né le 12/03/1985, j'ai mal au dos | 12/03/1985;1985 | j'ai mal au dos"
      })
  void lesDonneesPersonnellesSontRetirees(String question, String secrets, String kept) {
    String anonymized = Anonymizer.anonymize(question);

    assertThat(anonymized).doesNotContain(secrets.split(";")).contains(kept);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "J'ai 45 ans et 39,5 de fièvre depuis 10 jours.",
        "Je suis enceinte de 3 mois, ma tension est de 120/80 puis 130/85.",
        "Je suis diabétique, qui consulter ?",
        "JE SUIS ENCEINTE DE TROIS MOIS"
      })
  void lesInformationsUtilesALOrientationRestent(String question) {
    assertThat(Anonymizer.anonymize(question)).isEqualTo(question);
  }
}
