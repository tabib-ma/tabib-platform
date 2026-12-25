package com.teleconsult.assistant.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.assistant.domain.exception.AssistantException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Une suggestion est complète et porte les médecins trouvés, jamais ceux de l'IA. */
class SpecialtySuggestionTest {

  @Test
  void lesMedecinsTrouvesCompletentLaSuggestion() {
    DoctorCard.Specialty cardiology = new DoctorCard.Specialty("CARDIOLOGY", "Cardiologie");
    DoctorCard card =
        new DoctorCard(UUID.randomUUID(), "Dr Exemple", List.of(cardiology), "VIDEO", 30);

    assertThat(
            new SpecialtySuggestion("CARDIOLOGY", Confidence.LOW, "Texte")
                .withDoctors(List.of(card))
                .doctors())
        .containsExactly(card);
  }

  @Test
  void uneReponseIncompleteDeLIaEstRefusee() {
    assertThatThrownBy(() -> new SpecialtySuggestion("CARDIOLOGY", null, "Texte"))
        .isInstanceOf(AssistantException.class);
    assertThatThrownBy(() -> new SpecialtySuggestion("CARDIOLOGY", Confidence.LOW, " "))
        .isInstanceOf(AssistantException.class);
  }
}
