package com.teleconsult.assistant.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.assistant.application.command.OrientPatientHandler;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.DoctorCard;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sans adaptateur réel, le service démarre : 503 pour une question banale, alerte pour une urgence.
 * Contrats : contracts/errors/assistant-errors.json, contracts/http/assistant/.
 */
@ExtendWith(OutputCaptureExtension.class)
@Import(OrientationUnavailableTest.JwtTestConfig.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "logging.level.org.springframework.web=DEBUG",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
class OrientationUnavailableTest {

  private static final UUID PATIENT_ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
  private static final String MARKER = "zorglub7391";
  private static final Path EXAMPLE =
      Path.of("..", "contracts/examples/valid/orientation-response/suggestion.json");

  private final JsonMapper json = new JsonMapper();

  @Value("${local.server.port}")
  private int port;

  @Test
  void uneQuestionBanaleRend503SansJournaliserLaQuestion(CapturedOutput output) throws Exception {
    HttpResponse<String> response = post("{\"question\":\"" + MARKER + " mal au genou\"}");

    assertThat(response.statusCode()).isEqualTo(503);
    assertThat(response.headers().firstValue("Content-Type").orElse(""))
        .startsWith("application/problem+json");
    assertThat(json.readTree(response.body()).get("code").asString())
        .isEqualTo("ASSIST_UNAVAILABLE");
    assertThat(response.body()).doesNotContain(MARKER);
    assertThat(output.getAll()).contains("ASSIST_UNAVAILABLE").doesNotContain(MARKER);
  }

  @Test
  void uneUrgenceRepondMemeSansIa() throws Exception {
    HttpResponse<String> response = post("{\"question\":\"Mon père fait un A.V.C. !\"}");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(json.readTree(response.body()).get("emergency").asBoolean()).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"{}", "{\"question\":null}", "{\"question\":\"            \"}"})
  void uneQuestionAbsenteOuBlancheEstRefusee(String body) throws Exception {
    HttpResponse<String> response = post(body);

    assertThat(response.statusCode()).isEqualTo(422);
    assertThat(json.readTree(response.body()).get("code").asString())
        .isEqualTo("ASSIST_QUESTION_INVALID");
  }

  @Test
  void uneSuggestionSuitLExempleDuContrat() throws Exception {
    JsonNode expected = json.readTree(Files.readString(EXAMPLE));
    DoctorCard card = json.treeToValue(expected.get("doctors").get(0), DoctorCard.class);
    SpecialtySuggestion fromAi =
        new SpecialtySuggestion(
            "CARDIOLOGY", Confidence.MEDIUM, expected.get("explanation").asString());
    OrientPatientHandler handler =
        new OrientPatientHandler((question, codes) -> fromAi, (code, limit) -> List.of(card));

    OrientationResponse response =
        OrientationResponse.from(handler.handle(PATIENT_ID, "Une question banale"));

    assertThat(json.<JsonNode>valueToTree(response)).isEqualTo(expected);
  }

  @Test
  void unCodeHorsContratDevientLaMedecineGenerale() {
    OrientPatientHandler handler =
        new OrientPatientHandler(
            (question, codes) -> new SpecialtySuggestion("cardio ?", Confidence.HIGH, "Texte"),
            (code, limit) -> List.of());

    assertThat(handler.handle(PATIENT_ID, "Une question banale"))
        .isInstanceOfSatisfying(
            SpecialtySuggestion.class,
            found -> {
              assertThat(found.specialtyCode()).isEqualTo("GENERAL_MEDICINE");
              assertThat(found.confidence()).isEqualTo(Confidence.LOW);
            });
  }

  @Test
  void uneReponseIncompleteDeLIaEstRefusee() {
    assertThatThrownBy(() -> new SpecialtySuggestion("CARDIOLOGY", null, "Texte"))
        .isInstanceOf(AssistantException.class);
    assertThatThrownBy(() -> new SpecialtySuggestion("CARDIOLOGY", Confidence.LOW, " "))
        .isInstanceOf(AssistantException.class);
  }

  @Test
  void laLongueurCompteLesCaracteresUnicode() {
    OrientPatientHandler handler =
        new OrientPatientHandler((question, codes) -> null, (code, limit) -> List.of());

    assertThatThrownBy(() -> handler.handle(PATIENT_ID, "😀".repeat(9)))
        .isInstanceOf(AssistantException.class);
  }

  private HttpResponse<String> post(String body) throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/assistant/orientation"))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer PATIENT")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
  }

  /** Le jeton de test est le nom du rôle. */
  @TestConfiguration
  static class JwtTestConfig {
    @Bean
    JwtDecoder jwtDecoder() {
      return role ->
          Jwt.withTokenValue(role)
              .header("alg", "none")
              .subject(PATIENT_ID.toString())
              .claim("roles", List.of(role))
              .claim("mfa", false)
              .build();
    }
  }
}
