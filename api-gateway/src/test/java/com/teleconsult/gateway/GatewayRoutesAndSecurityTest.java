package com.teleconsult.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.teleconsult.gateway.filter.CorrelationIdFilter;
import com.teleconsult.gateway.security.JwksCache;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Tests GW-R : routes, JWT, rôles, erreurs RFC 9457, corrélation et CORS. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.config.import=file:../config-repo/api-gateway.yml")
class GatewayRoutesAndSecurityTest {
  static final String ISSUER = "https://tabib.ma/auth", AUDIENCE = "tabib-api";
  static final String ALLOWED_ORIGIN = "http://localhost:5173",
      CORRELATION_HEADER = CorrelationIdFilter.HEADER_NAME,
      DOCTOR_PATH = "/api/doctors/11111111-1111-4111-8111-111111111111";
  static final UUID USER_ID = UUID.fromString("55555555-5555-4555-8555-555555555555");
  static final ContractSchemaValidator SCHEMA = ContractSchemaValidator.create();
  static final JsonMapper JSON = new JsonMapper();
  static final RSAKey PRIMARY_KEY = generateRsaKey("key-2027-01"),
      ROTATED_KEY = generateRsaKey("key-2027-02"),
      ROGUE_KEY = generateRsaKey("key-rogue-01");
  static final AtomicReference<String> CURRENT_JWKS = new AtomicReference<>();
  static final String[] SERVICES = {"auth-service", "doctor-service", "appointment-service"};
  static final HttpServer[] STUB_SERVERS = new HttpServer[SERVICES.length];
  @LocalServerPort int serverPort;
  @Autowired JwksCache jwksCache;
  WebTestClient webClient;

  @BeforeAll
  static void startStubServers() throws IOException {
    for (int index = 0; index < SERVICES.length; index++) {
      String serviceName = SERVICES[index];
      boolean exposeJwks = index == 0;
      STUB_SERVERS[index] = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      STUB_SERVERS[index].createContext(
          "/", exchange -> handleStub(exchange, serviceName, exposeJwks));
      STUB_SERVERS[index].start();
    }
  }

  @AfterAll
  static void stopStubServers() {
    for (var server : STUB_SERVERS) server.stop(0);
  }

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.cloud.config.enabled", () -> "false");
    registry.add("eureka.client.enabled", () -> "false");
    registry.add("management.endpoint.health.probes.enabled", () -> "true");
    registry.add("management.endpoints.web.exposure.include", () -> "health,info");
    for (int index = 0; index < SERVICES.length; index++) {
      String uri = "http://127.0.0.1:" + STUB_SERVERS[index].getAddress().getPort();
      registry.add(
          "spring.cloud.discovery.client.simple.instances." + SERVICES[index] + "[0].uri",
          () -> uri);
    }
    String jwks =
        "http://127.0.0.1:" + STUB_SERVERS[0].getAddress().getPort() + "/.well-known/jwks.json";
    registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> jwks);
  }

  @BeforeEach
  void setUp() {
    CURRENT_JWKS.set(new JWKSet(PRIMARY_KEY.toPublicJWK()).toString());
    webClient = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + serverPort).build();
  }

  @Test
  void allowsPublicAuthAndCatalogRoutesWithoutToken() {
    for (String path :
        List.of(
            "/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/mfa/verify"))
      assertRoutedTo("POST", path, null, "auth-service");
    SCHEMA.assertValid(
        "http/auth/jwks.schema.json",
        exchange("GET", "/.well-known/jwks.json", null, 200).getResponseBody());
    for (String path :
        List.of("/api/specialties", "/api/doctors", DOCTOR_PATH, DOCTOR_PATH + "/slots"))
      assertRoutedTo("GET", path, null, "doctor-service");
    for (String path : List.of("/actuator/health", "/actuator/health/liveness"))
      exchange("GET", path, null, 200);
    assertRoutedTo("GET", DOCTOR_PATH + "/booked-slots", null, "appointment-service");
  }

  @Test
  void rejectsDoctorsMeAndProtectedRoutesWithoutToken() {
    assertProblem("PUT", "/api/doctors/me", null, 401, "COMMON_UNAUTHORIZED");
    for (String path :
        List.of(
            "/api/doctors/me",
            DOCTOR_PATH + "/schedule",
            "/api/auth/me",
            "/api/appointments/me",
            "/api/auth/login",
            "/actuator/info")) assertProblem("GET", path, null, 401, "COMMON_UNAUTHORIZED");
  }

  @Test
  void acceptsValidJwtAndSupportsKeyRotation() throws Exception {
    String primaryToken = token("PATIENT", false);
    SCHEMA.assertValid(
        "http/auth/jwt-claims.schema.json",
        SignedJWT.parse(primaryToken).getJWTClaimsSet().toString());
    assertRoutedTo("GET", "/api/appointments/me", primaryToken, "appointment-service");
    CURRENT_JWKS.set(
        new JWKSet(List.of(PRIMARY_KEY.toPublicJWK(), ROTATED_KEY.toPublicJWK())).toString());
    String rotatedToken = signToken(ROTATED_KEY, ISSUER, AUDIENCE, List.of("PATIENT"), false, 300);
    assertRoutedTo("GET", "/api/appointments/me", rotatedToken, "appointment-service");
    CURRENT_JWKS.set(new JWKSet(PRIMARY_KEY).toString(false));
    assertThatThrownBy(() -> jwksCache.refresh().block()).hasMessageContaining("privée");
  }

  @Test
  void rejectsExpiredWrongIssuerAudienceSignatureAndMissingClaims() throws Exception {
    var invalidTokens =
        List.of(
            signToken(PRIMARY_KEY, ISSUER, AUDIENCE, List.of("PATIENT"), true, -60),
            signToken(PRIMARY_KEY, "https://evil.example", AUDIENCE, List.of("PATIENT"), true, 300),
            signToken(PRIMARY_KEY, ISSUER, "other-api", List.of("PATIENT"), true, 300),
            signToken(ROGUE_KEY, ISSUER, AUDIENCE, List.of("DOCTOR"), true, 300),
            signToken(PRIMARY_KEY, ISSUER, AUDIENCE, null, true, 300),
            signToken(PRIMARY_KEY, ISSUER, AUDIENCE, List.of("DOCTOR"), null, 300));
    for (String invalidToken : invalidTokens)
      assertProblem("GET", "/api/appointments/me", invalidToken, 401, "COMMON_UNAUTHORIZED");
  }

  @Test
  void restrictsAdminRoutesToAdminRole() throws Exception {
    String patientToken = token("PATIENT", true), adminToken = token("ADMIN", false);
    assertProblem("GET", "/api/admin/users", patientToken, 403, "COMMON_FORBIDDEN");
    assertProblem("POST", "/api/admin/specialties", patientToken, 403, "COMMON_FORBIDDEN");
    assertRoutedTo("GET", "/api/admin/users", adminToken, "auth-service");
    assertRoutedTo("POST", "/api/admin/specialties", adminToken, "doctor-service");
    assertRoutedTo("GET", "/api/admin/appointments/stats", adminToken, "appointment-service");
  }

  @Test
  void returnsNotFoundAndServiceUnavailableAsProblemJson() throws Exception {
    String patientToken = token("PATIENT", false);
    assertProblem("GET", "/api/inconnu", patientToken, 404, "COMMON_ROUTE_NOT_FOUND");
    assertProblem(
        "POST", "/api/assistant/orientation", patientToken, 503, "COMMON_SERVICE_UNAVAILABLE");
  }

  @Test
  void propagatesCorrelationIdOnceAndGeneratesWhenInvalid() throws Exception {
    String patientToken = token("PATIENT", false);
    var correlationHeaders = Map.of(CORRELATION_HEADER, "corr-42");
    var valid = exchange("GET", "/api/appointments/me", patientToken, correlationHeaders, 200);
    assertThat(valid.getResponseHeaders().get(CORRELATION_HEADER)).containsExactly("corr-42");
    assertThat(echoedHeaders(valid).get("x-correlation-id").asString()).isEqualTo("corr-42");
    for (String candidate : List.of("", "bad id!")) {
      var headers =
          candidate.isEmpty() ? Map.<String, String>of() : Map.of(CORRELATION_HEADER, candidate);
      var result = exchange("GET", "/api/appointments/me", patientToken, headers, 200);
      var correlationIds = result.getResponseHeaders().get(CORRELATION_HEADER);
      assertThat(correlationIds).hasSize(1);
      assertThat(UUID.fromString(correlationIds.getFirst())).isNotNull();
      assertThat(echoedHeaders(result).get("x-correlation-id").asString())
          .isEqualTo(correlationIds.getFirst());
    }
  }

  @Test
  void stripsInternalHeadersAndForwardsClientHeaders() throws Exception {
    String patientToken = token("PATIENT", false);
    var forbidden = List.of("X-User-Id", "X-User-Roles", "X-User-Mfa", "X-Internal-Source");
    var requestHeaders = new LinkedHashMap<String, String>();
    requestHeaders.put("Idempotency-Key", USER_ID.toString());
    requestHeaders.put("Cookie", "refresh=dummy");
    forbidden.forEach(header -> requestHeaders.put(header, "spoof"));
    var headers =
        echoedHeaders(exchange("GET", "/api/appointments/me", patientToken, requestHeaders, 200));
    assertThat(headers.get("authorization").asString()).isEqualTo("Bearer " + patientToken);
    assertThat(headers.get("idempotency-key").asString()).isEqualTo(USER_ID.toString());
    assertThat(headers.get("cookie").asString()).isEqualTo("refresh=dummy");
    forbidden.forEach(header -> assertThat(headers.get(header.toLowerCase(Locale.ROOT))).isNull());
  }

  @Test
  void allowsCorsBehindNginxAndRejectsDisallowedOrigin() {
    assertCors("POST", ALLOWED_ORIGIN, 200, Map.of("Host", "api-gateway"));
    assertCors("OPTIONS", ALLOWED_ORIGIN, 200, Map.of("Access-Control-Request-Method", "POST"));
    assertCors("POST", "https://evil.example", 403, Map.of());
    assertCors(
        "OPTIONS", "https://evil.example", 403, Map.of("Access-Control-Request-Method", "POST"));
  }

  void assertCors(String method, String origin, int status, Map<String, String> extraHeaders) {
    var headers = new LinkedHashMap<>(extraHeaders);
    headers.put("Origin", origin);
    var response = exchange(method, "/api/auth/login", null, headers, status).getResponseHeaders();
    String allowOrigin = response.getFirst("Access-Control-Allow-Origin");
    if (status == 200) {
      assertThat(allowOrigin).isEqualTo(ALLOWED_ORIGIN);
      assertThat(response.getFirst("Access-Control-Allow-Credentials")).isEqualTo("true");
    } else assertThat(allowOrigin).isNull();
  }

  EntityExchangeResult<String> exchange(String method, String path, String token, int status) {
    return exchange(method, path, token, Map.of(), status);
  }

  EntityExchangeResult<String> exchange(
      String method, String path, String token, Map<String, String> headers, int status) {
    var request = webClient.method(HttpMethod.valueOf(method)).uri(path);
    if (token != null) request = request.header("Authorization", "Bearer " + token);
    headers.forEach(request::header);
    return request
        .exchange()
        .expectStatus()
        .isEqualTo(status)
        .expectBody(String.class)
        .returnResult();
  }

  JsonNode echoedHeaders(EntityExchangeResult<String> result) {
    return JSON.readTree(result.getResponseBody()).get("headers");
  }

  void assertRoutedTo(String method, String path, String token, String expectedService) {
    assertThat(
            JSON.readTree(exchange(method, path, token, 200).getResponseBody())
                .get("service")
                .asString())
        .isEqualTo(expectedService);
  }

  void assertProblem(String method, String path, String token, int status, String errorCode) {
    var result = exchange(method, path, token, status);
    assertThat(result.getResponseHeaders().getContentType())
        .isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
    SCHEMA.assertValid("http/problem-detail.schema.json", result.getResponseBody());
    JsonNode json = JSON.readTree(result.getResponseBody());
    assertThat(json.get("code").asString()).isEqualTo(errorCode);
    assertThat(result.getResponseHeaders().get(CORRELATION_HEADER))
        .containsExactly(json.get("correlationId").asString());
  }

  static void handleStub(HttpExchange exchange, String service, boolean jwks) throws IOException {
    String path = exchange.getRequestURI().getPath();
    boolean isJwks = jwks && "/.well-known/jwks.json".equals(path);
    String corrId = exchange.getRequestHeaders().getFirst(CORRELATION_HEADER);
    if (corrId != null && !isJwks) exchange.getResponseHeaders().add(CORRELATION_HEADER, corrId);
    var headers = new LinkedHashMap<String, String>();
    exchange
        .getRequestHeaders()
        .forEach((k, v) -> headers.put(k.toLowerCase(Locale.ROOT), v.getFirst()));
    String body =
        JSON.writeValueAsString(Map.of("service", service, "path", path, "headers", headers));
    byte[] bytes = (isJwks ? CURRENT_JWKS.get() : body).getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(200, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }

  static String token(String role, boolean mfa) throws Exception {
    return signToken(PRIMARY_KEY, ISSUER, AUDIENCE, List.of(role), mfa, 300);
  }

  static String signToken(
      RSAKey key, String iss, String aud, List<String> roles, Boolean mfa, long ttl)
      throws Exception {
    Instant now = Instant.now();
    var claims =
        new JWTClaimsSet.Builder()
            .subject(USER_ID.toString())
            .issuer(iss)
            .audience(aud)
            .issueTime(Date.from(now.minusSeconds(10)))
            .expirationTime(Date.from(now.plusSeconds(ttl)))
            .jwtID(UUID.randomUUID().toString());
    if (roles != null) claims.claim("roles", roles);
    if (mfa != null) claims.claim("mfa", mfa);
    var header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build();
    var signed = new SignedJWT(header, claims.build());
    signed.sign(new RSASSASigner(key.toRSAPrivateKey()));
    return signed.serialize();
  }

  static RSAKey generateRsaKey(String keyId) {
    try {
      return new RSAKeyGenerator(2048)
          .keyID(keyId)
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .generate();
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
