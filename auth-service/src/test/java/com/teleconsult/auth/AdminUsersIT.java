package com.teleconsult.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.login.service.AccessTokenService;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Administration des comptes avec de vrais jetons (AU-06). Contrats : http/auth/user-*. */
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.cloud.config.enabled=false",
      "spring.cloud.discovery.enabled=false",
      "spring.jpa.hibernate.ddl-auto=validate",
      "platform.outbox.poll-delay-ms=3600000",
      "tabib.security.mfa-required=false"
    })
class AdminUsersIT {

  private static final String PASSWORD = "Correct-Horse-42";
  private static final String PHONE = "telephone-chiffre";
  private static final String REFRESH = "/api/auth/refresh";
  private static final String SESSION = "http/auth/login-response.schema.json";
  private static final String USERS = "/api/admin/users";

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();

  @LocalServerPort private int port;
  @Autowired private JdbcClient jdbc;
  @Autowired private UserAccountRepository users;
  @Autowired private PasswordEncoder passwords;
  @Autowired private AccessTokenService accessTokens;
  @MockitoSpyBean private OutboxEventPublisher events;

  private UserAccount admin;
  private UserAccount patient;
  private String token;

  @BeforeEach
  void connecteUnAdmin() {
    admin = create(Role.ADMIN);
    patient = create(Role.PATIENT);
    token = tokenOf(login(admin));
  }

  @Test
  void reserveLesDeuxRoutesAuxAdmins() {
    assertProblem(list(null, ""), 401, "COMMON_UNAUTHORIZED");
    assertProblem(changeStatus(null, patient, "DISABLED"), 401, "COMMON_UNAUTHORIZED");
    for (UserAccount user : List.of(patient, create(Role.DOCTOR))) {
      String other = tokenOf(login(user));
      assertProblem(list(other, ""), 403, "COMMON_FORBIDDEN");
      assertProblem(changeStatus(other, patient, "DISABLED"), 403, "COMMON_FORBIDDEN");
    }
    assertThat(reload(patient).status()).isEqualTo(UserStatus.ACTIVE);
    assertThat(list(token, "").getStatusCode().value()).isEqualTo(200);
  }

  @Test
  void listeLesComptesParPageAvecFiltres() {
    changeStatus(token, patient, "DISABLED");
    JsonNode page = valid("http/auth/user-page.schema.json", list(token, "?page=0&size=1"));
    assertThat(page.get("content").size()).isEqualTo(1);
    assertThat(page.get("size").asInt()).isEqualTo(1);
    assertThat(page.get("totalElements").asLong()).isEqualTo(users.count());
    String filters = "?role=PATIENT&status=DISABLED&size=100";
    JsonNode filtered = valid("http/auth/user-page.schema.json", list(token, filters));
    assertThat(filtered.get("content"))
        .anyMatch(u -> u.get("id").asString().equals(patient.id().toString()))
        .allMatch(u -> u.get("status").asString().equals("DISABLED"))
        .allMatch(u -> u.get("roles").get(0).asString().equals("PATIENT"));
  }

  @Test
  void refuseLesParametresEtLesCorpsInvalides() {
    for (String query : List.of("?size=0", "?size=101", "?page=-1", "?role=ROOT", "?status=X")) {
      assertProblem(list(token, query), 400, "COMMON_VALIDATION_FAILED");
    }
    assertProblem(changeStatus(token, patient, "DELETED"), 400, "COMMON_VALIDATION_FAILED");
    assertProblem(patch(token, patient.id(), Map.of()), 400, "COMMON_VALIDATION_FAILED");
    assertProblem(patch(token, "abc", Map.of("status", "ACTIVE")), 400, "COMMON_VALIDATION_FAILED");
  }

  @Test
  void desactiveSansSecretNiChangementDeRole(CapturedOutput logs) {
    String refreshToken = cookieOf(login(patient)).split("=")[1];
    var body = Map.of("status", "DISABLED", "role", "ADMIN", "roles", List.of("ADMIN"));
    var disabled = patch(token, patient.id(), body);
    changeStatus(token, patient, "DISABLED");
    JsonNode profile = valid("http/auth/user-profile.schema.json", disabled);
    assertThat(profile.get("status").asString()).isEqualTo("DISABLED");
    assertThat(reload(patient).roles()).containsExactly(Role.PATIENT);
    assertThat(send("POST", USERS, body, token, "").getStatusCode().isError()).isTrue();
    assertThat(eventsOf(patient)).as("statut inchangé : pas de second événement").hasSize(1);
    String event = eventsOf(patient).getFirst();
    contracts.assertValid("events/user-event.schema.json", event);
    assertThat(event).contains("USER_STATUS_CHANGED", "\"status\":\"DISABLED\"");
    String page = list(token, "?size=100").getBody();
    String all = String.join("\n", disabled.getBody(), event, page, logs.getAll());
    assertThat(all).doesNotContain(PASSWORD, PHONE, token, refreshToken);
    assertThat(all).doesNotContain(patient.passwordHash(), admin.passwordHash());
  }

  @Test
  void fermeLAccesPuisLeRouvre() {
    String cookie = cookieOf(login(patient));
    changeStatus(token, patient, "DISABLED");
    assertProblem(send("POST", REFRESH, null, null, cookie), 401, "AUTH_REFRESH_INVALID");
    assertProblem(login(patient), 401, "AUTH_INVALID_CREDENTIALS");
    changeStatus(token, patient, "ACTIVE");
    valid(SESSION, send("POST", REFRESH, null, null, cookieOf(login(patient))));
    assertThat(eventsOf(patient)).hasSize(2);
  }

  @Test
  void refuseDeSeDesactiverSoiMemeEtUnCompteInconnu() {
    assertProblem(changeStatus(token, admin, "DISABLED"), 409, "AUTH_CANNOT_DISABLE_SELF");
    assertThat(reload(admin).status()).isEqualTo(UserStatus.ACTIVE);
    assertThat(eventsOf(admin)).isEmpty();
    var unknown = patch(token, UUID.randomUUID(), Map.of("status", "DISABLED"));
    assertProblem(unknown, 404, "AUTH_USER_NOT_FOUND");
  }

  @Test
  void annuleLeStatutEtLEvenementSiLaTransactionEchoue() {
    Answer<Object> failAfterInsert =
        call -> {
          call.callRealMethod();
          throw new IllegalStateException("panne simulée après l'outbox");
        };
    doAnswer(failAfterInsert).when(events).publish(any(), any());
    assertProblem(changeStatus(token, patient, "DISABLED"), 500, "COMMON_INTERNAL_ERROR");
    assertThat(reload(patient).status()).isEqualTo(UserStatus.ACTIVE);
    assertThat(eventsOf(patient)).isEmpty();
  }

  /** Le contrat exige mfa=true ; tabib.security.mfa-required l'active (ST-R3). */
  @Nested
  @TestPropertySource(properties = "tabib.security.mfa-required=true")
  class AvecMfaExigee {

    @Test
    void exigeUnJetonMfa() {
      assertProblem(list(token, ""), 403, "COMMON_MFA_REQUIRED");
      assertProblem(changeStatus(token, patient, "DISABLED"), 403, "COMMON_MFA_REQUIRED");
      var allowed = changeStatus(accessTokens.issue(admin, true), patient, "DISABLED");
      assertThat(allowed.getStatusCode().value()).isEqualTo(200);
    }
  }

  private UserAccount create(Role role) {
    String email = "user-" + UUID.randomUUID() + "@example.ma";
    String hash = passwords.encode(PASSWORD);
    return users.save(UserAccount.create(email, hash, "Amina", "Idrissi", PHONE, role));
  }

  private UserAccount reload(UserAccount user) {
    return users.findById(user.id()).orElseThrow();
  }

  private List<String> eventsOf(UserAccount user) {
    String sql = "SELECT payload FROM outbox WHERE topic = 'user-events' AND message_key = ?";
    return jdbc.sql(sql).param(user.id().toString()).query(String.class).list();
  }

  private JsonNode valid(String schema, ResponseEntity<String> reply) {
    contracts.assertValid(schema, reply.getBody());
    return new JsonMapper().readTree(reply.getBody());
  }

  private void assertProblem(ResponseEntity<String> reply, int status, String code) {
    assertThat(reply.getStatusCode().value()).isEqualTo(status);
    JsonNode problem = valid("http/problem-detail.schema.json", reply);
    assertThat(problem.get("code").asString()).isEqualTo(code);
  }

  private ResponseEntity<String> list(String bearer, String query) {
    return send("GET", USERS + query, null, bearer, "");
  }

  private ResponseEntity<String> changeStatus(String bearer, UserAccount user, String status) {
    return patch(bearer, user.id(), Map.of("status", status));
  }

  private ResponseEntity<String> patch(String bearer, Object id, Object body) {
    return send("PATCH", USERS + "/" + id + "/status", body, bearer, "");
  }

  private ResponseEntity<String> login(UserAccount user) {
    var body = Map.of("email", user.email(), "password", PASSWORD);
    return send("POST", "/api/auth/login", body, null, "");
  }

  private String tokenOf(ResponseEntity<String> session) {
    return valid(SESSION, session).get("accessToken").asString();
  }

  private static String cookieOf(ResponseEntity<String> session) {
    return session.getHeaders().getFirst("Set-Cookie").split(";")[0];
  }

  private ResponseEntity<String> send(
      String method, String path, Object body, String bearer, String cookie) {
    var request = RestClient.create("http://localhost:" + port).method(HttpMethod.valueOf(method));
    request.uri(path).header("Cookie", cookie);
    if (bearer != null) {
      request.header("Authorization", "Bearer " + bearer);
    }
    if (body != null) {
      request.body(body);
    }
    return request.retrieve().onStatus(any -> true, (sent, reply) -> {}).toEntity(String.class);
  }
}
