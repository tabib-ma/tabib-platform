package com.teleconsult.assistant.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.teleconsult.assistant.application.command.OrientPatientHandler;
import com.teleconsult.assistant.domain.model.Confidence;
import com.teleconsult.assistant.domain.model.EmergencyAlert;
import com.teleconsult.assistant.domain.model.SpecialtySuggestion;
import com.teleconsult.assistant.domain.port.AiAssistantPort;
import com.teleconsult.assistant.domain.port.DoctorSearchPort;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * L'urgence court-circuite l'IA, de l'API au handler. Contrats :
 * contracts/openapi/assistant-service.yaml, contracts/http/assistant/, contracts/errors/.
 */
@Import(OrientationEmergencyTest.JwtTestConfig.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "eureka.client.enabled=false",
      "logging.level.com.teleconsult=TRACE",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
class OrientationEmergencyTest {

  private static final Path CONTRACTS = Path.of("..", "contracts");
  private static final String MARKER = "zorglub7391";
  private static final UUID PATIENT_ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");

  private final HttpClient http = HttpClient.newHttpClient();
  private final JsonMapper json = new JsonMapper();

  @Value("${local.server.port}")
  private int port;

  @Autowired private OrientPatientHandler handler;
  @MockitoBean private AiAssistantPort ai;
  @MockitoBean private DoctorSearchPort doctors;

  @ParameterizedTest
  @MethodSource("com.teleconsult.assistant.EmergencyQuestions#emergencies")
  void uneUrgenceRendLAlerteSansAppelerLIaNiLaRecherche(String question) throws Exception {
    when(ai.suggestSpecialty(any(), any())).thenThrow(new AssertionError("IA appelée"));
    when(doctors.verifiedDoctors(any(), anyInt())).thenThrow(new AssertionError("recherche"));

    assertThat(handler.handle(PATIENT_ID, question)).isInstanceOf(EmergencyAlert.class);
    HttpResponse<String> response = ask(question, "PATIENT");

    assertThat(response.statusCode()).isEqualTo(200);
    assertEmergencyMatchesSchema(json.readTree(response.body()));
    verifyNoInteractions(ai, doctors);
  }

  @ParameterizedTest
  @MethodSource("com.teleconsult.assistant.EmergencyQuestions#ordinary")
  void uneQuestionBanaleEstConfieeALIa(String question) {
    stubSuggestion();

    assertThat(handler.handle(PATIENT_ID, question)).isInstanceOf(SpecialtySuggestion.class);
    verify(ai).suggestSpecialty(any(), any());
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 3, 9, 1001})
  void uneQuestionVideTropCourteOuTropLongueEstRefusee(int length) throws Exception {
    assertProblem(ask("a".repeat(length), "PATIENT"), 422, "ASSIST_QUESTION_INVALID");
    verifyNoInteractions(ai, doctors);
  }

  @ParameterizedTest
  @ValueSource(ints = {10, 1000})
  void lesLongueursLimitesSontAcceptees(int length) throws Exception {
    String question = "hémorragie" + ".".repeat(length - 10);
    assertThat(ask(question, "PATIENT").statusCode()).isEqualTo(200);
  }

  @Test
  void laRouteEstReserveeAuPatientConnecte() throws Exception {
    String question = "Bonjour, hémorragie, que faire ?";
    assertProblem(ask(question, null), 401, "COMMON_UNAUTHORIZED");
    assertProblem(ask(question, "DOCTOR"), 403, "COMMON_FORBIDDEN");
  }

  @Test
  void laQuestionNApparaitDansAucunLog() throws Exception {
    stubSuggestion();
    Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    ListAppender<ILoggingEvent> logs = new ListAppender<>();
    logs.start();
    root.addAppender(logs);
    try {
      LoggerFactory.getLogger(getClass()).info("témoin");
      ask(MARKER + " hémorragie", "PATIENT");
      ask(MARKER + " mal au genou", "PATIENT");
      ask(MARKER.substring(0, 9), "PATIENT");
      ask(MARKER.repeat(100), "PATIENT");
      ask(MARKER + " hémorragie", null);
    } finally {
      root.detachAppender(logs);
    }

    verify(ai).suggestSpecialty(any(), any());
    assertThat(List.copyOf(logs.list))
        .extracting(OrientationEmergencyTest::fullText)
        .anyMatch(text -> text.contains("témoin"))
        .noneMatch(text -> text.contains(MARKER.substring(0, 9)));
  }

  private void stubSuggestion() {
    when(ai.suggestSpecialty(any(), any()))
        .thenReturn(new SpecialtySuggestion("CARDIOLOGY", Confidence.MEDIUM, "Avis conseillé."));
  }

  private void assertEmergencyMatchesSchema(JsonNode body) throws Exception {
    Path schema = CONTRACTS.resolve("http/assistant/orientation-response.schema.json");
    JsonNode properties = json.readTree(Files.readString(schema)).at("/oneOf/0/properties");

    assertThat(body.propertyNames())
        .containsExactlyInAnyOrderElementsOf(properties.propertyNames());
    for (String name : List.of("emergency", "emergencyNumber", "disclaimer")) {
      assertThat(body.get(name)).as(name).isEqualTo(properties.get(name).get("const"));
    }
    assertThat(body.get("message").asString())
        .isNotBlank()
        .hasSizeLessThanOrEqualTo(properties.get("message").get("maxLength").asInt());
  }

  private void assertProblem(HttpResponse<String> response, int status, String code) {
    assertThat(response.statusCode()).isEqualTo(status);
    assertThat(response.headers().firstValue("Content-Type").orElse(""))
        .startsWith("application/problem+json");
    assertThat(json.readTree(response.body()).get("code").asString()).isEqualTo(code);
  }

  private HttpResponse<String> ask(String question, String bearer) throws Exception {
    String body = json.writeValueAsString(Map.of("question", question));
    HttpRequest.Builder request =
        HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/assistant/orientation"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body));
    if (bearer != null) {
      request.header("Authorization", "Bearer " + bearer);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static String fullText(ILoggingEvent event) {
    return event.getFormattedMessage()
        + event.getMDCPropertyMap()
        + event.getKeyValuePairs()
        + ThrowableProxyUtil.asString(event.getThrowableProxy());
  }

  /** Le jeton de test est le nom du rôle ; signature et expiration : PlatformSecurityTest. */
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
