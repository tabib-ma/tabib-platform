package com.teleconsult.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.KeySourceException;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.teleconsult.platform.autoconfigure.PlatformAutoConfiguration;
import com.teleconsult.platform.autoconfigure.PlatformSecurityAutoConfiguration;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import com.teleconsult.platform.correlation.CorrelationIdFilter;
import com.teleconsult.platform.errors.GlobalExceptionHandler;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.NoHandlerFoundException;

/** Tests JWT RS256, JwksCache, CurrentUser, roles, MFA et erreurs HTTP 400/404 (ST-R3). */
class PlatformSecurityTest {
  private static final UUID UID = UUID.fromString("55555555-5555-4555-8555-555555555555");
  private static final String ISS = "https://tabib.ma/auth", AUD = "tabib-api";
  private static final ContractSchemaValidator C = ContractSchemaValidator.create();
  private static final AtomicReference<String> JWKS = new AtomicReference<>();
  private static final AtomicInteger HITS = new AtomicInteger();
  private static final JwksCache CACHE =
      new JwksCache(
          () -> HITS.incrementAndGet() >= 0 ? JWKS.get() : "",
          Duration.ofMinutes(5),
          Clock.systemUTC());
  private static final RSAKey K1 = gen("key-2027-01"),
      K2 = gen("key-2027-02"),
      ROGUE = gen("key-rogue-01");

  @Test
  void activeBriquesServletSurchargeEtIsolationWebFluxSansSecurite() {
    var base =
        AutoConfigurations.of(
            PlatformAutoConfiguration.class, PlatformSecurityAutoConfiguration.class);
    var full =
        AutoConfigurations.of(
            PlatformAutoConfiguration.class,
            PlatformSecurityAutoConfiguration.class,
            OAuth2ResourceServerAutoConfiguration.class);
    String p =
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://auth.local/.well-known/jwks.json";
    var w = new WebApplicationContextRunner().withPropertyValues(p);
    JwtDecoder custom = t -> null;
    w.withConfiguration(full)
        .run(ctx -> {
          assertThat(ctx)
              .hasSingleBean(JwksCache.class)
              .hasSingleBean(JwtDecoder.class)
              .hasSingleBean(PlatformSecurityConfigurer.class)
              .doesNotHaveBean(SecurityFilterChain.class);
          var c = ctx.getBean(PlatformSecurityProperties.class);
          assertThat(List.of(c.mfaRequired(), c.issuer(), c.audience(), c.jwksCacheTtl()))
              .containsExactly(true, ISS, AUD, Duration.ofMinutes(5));
        });
    w.withConfiguration(full)
        .withBean(JwtDecoder.class, () -> custom)
        .run(ctx -> assertThat(ctx.getBean(JwtDecoder.class)).isSameAs(custom));
    new ReactiveWebApplicationContextRunner()
        .withConfiguration(base)
        .withPropertyValues(p)
        .run(ctx -> assertThat(ctx).hasNotFailed().doesNotHaveBean(JwtDecoder.class));
    new WebApplicationContextRunner()
        .withClassLoader(new FilteredClassLoader(SecurityFilterChain.class, JwtDecoder.class))
        .withConfiguration(base)
        .run(ctx ->
            assertThat(ctx).hasNotFailed().doesNotHaveBean(PlatformSecurityProperties.class));
  }

  @Test
  void valideJetonsRolesMfaRotationClePriveeEtErreursWeb() {
    String j = new JWKSet(K1.toPublicJWK()).toString();
    C.assertValid("http/auth/jwks.schema.json", j);
    JWKS.set(j);
    HITS.set(0);
    runner(true)
        .run(ctx -> {
          MockMvc mvc = mvc(ctx);
          mvc.perform(get("/public")).andExpect(status().isOk());
          for (String r : List.of("PATIENT", "DOCTOR", "ADMIN")) {
            var res =
                mvc.perform(
                        post("/me")
                            .header("Authorization", "Bearer " + tok(r, true))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":\"99999999-9999-4999-8999-999999999999\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(UID.toString()))
                    .andExpect(jsonPath("$.mfa").value(true))
                    .andReturn();
            assertThat(res.getResponse().getContentAsString()).contains("ROLE_" + r);
          }
          assertThat(HITS.get()).isEqualTo(1);
          JWKS.set(new JWKSet(List.of(K1.toPublicJWK(), K2.toPublicJWK())).toString());
          mvc.perform(bearer("/public", sign(K2, ISS, AUD, List.of("PATIENT"), false, 300)))
              .andExpect(status().isOk());
          assertThat(HITS.get()).isEqualTo(2);
          String doc = tok("DOCTOR", true), pat = tok("PATIENT", false);
          C.assertValid(
              "http/auth/jwt-claims.schema.json",
              SignedJWT.parse(doc).getJWTClaimsSet().toString());
          assertThat(prob(mvc, "/items/" + UID, doc, 400, "COMMON_VALIDATION_FAILED"))
              .contains("\"field\":\"date\"");
          assertThat(
                  prob(
                      mvc, "/items/bad-uuid?date=2027-01-01", doc, 400, "COMMON_VALIDATION_FAILED"))
              .contains("\"field\":\"id\"")
              .doesNotContain("java.util.UUID");
          prob(mvc, "/inconnue", doc, 404, "COMMON_ROUTE_NOT_FOUND");
          var h = ctx.getBean(GlobalExceptionHandler.class);
          var nh = h.handleNotFound(new NoHandlerFoundException("GET", "/x", HttpHeaders.EMPTY));
          assertThat(nh.getProperties()).containsEntry("code", "COMMON_ROUTE_NOT_FOUND");
          assertThatThrownBy(() -> h.handleUnexpected(new AuthorizationDeniedException("x")))
              .isInstanceOf(AccessDeniedException.class);
          assertThatThrownBy(() -> h.handleUnexpected(new BadCredentialsException("x")))
              .isInstanceOf(BadCredentialsException.class);
          prob(mvc, "/method-admin", null, 401, "COMMON_UNAUTHORIZED");
          for (String t :
              List.of(
                  sign(K1, ISS, AUD, List.of("DOCTOR"), true, -60),
                  sign(ROGUE, ISS, AUD, List.of("DOCTOR"), true, 300),
                  sign(K1, "https://evil.example", AUD, List.of("DOCTOR"), true, 300),
                  sign(K1, ISS, "autre", List.of("DOCTOR"), true, 300),
                  sign(K1, ISS, AUD, null, true, 300),
                  sign(K1, ISS, AUD, List.of("DOCTOR"), null, 300)))
            prob(mvc, "/method-admin", t, 401, "COMMON_UNAUTHORIZED");
          for (String p : List.of("/filter-admin", "/method-admin", "/sensitive"))
            prob(mvc, p, pat, 403, "COMMON_FORBIDDEN");
          prob(mvc, "/sensitive", tok("DOCTOR", false), 403, "COMMON_MFA_REQUIRED");
          mvc.perform(bearer("/sensitive", doc)).andExpect(status().isOk());
        });
    runner(false)
        .run(ctx ->
            mvc(ctx)
                .perform(bearer("/sensitive", tok("DOCTOR", false)))
                .andExpect(status().isOk()));
    String priv = new JWKSet(K1).toString(false);
    C.assertInvalid("http/auth/jwks.schema.json", priv);
    var sel = new JWKSelector(new JWKMatcher.Builder().keyID(K1.getKeyID()).build());
    assertThatThrownBy(() ->
            new JwksCache(() -> priv, Duration.ofMinutes(5), Clock.systemUTC()).get(sel, null))
        .isInstanceOf(KeySourceException.class);
  }

  private WebApplicationContextRunner runner(boolean mfa) {
    return new WebApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                ConfigurationPropertiesAutoConfiguration.class,
                JacksonAutoConfiguration.class,
                DispatcherServletAutoConfiguration.class,
                WebMvcAutoConfiguration.class,
                SecurityAutoConfiguration.class,
                ServletWebSecurityAutoConfiguration.class,
                OAuth2ResourceServerAutoConfiguration.class,
                PlatformAutoConfiguration.class,
                PlatformSecurityAutoConfiguration.class))
        .withBean(JwksCache.class, () -> CACHE)
        .withUserConfiguration(TestApp.class)
        .withPropertyValues("tabib.security.mfa-required=" + mfa);
  }

  private static RSAKey gen(String kid) {
    try {
      return new RSAKeyGenerator(2048)
          .keyID(kid)
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .generate();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static RequestBuilder bearer(String p, String t) {
    return get(p).header("Authorization", "Bearer " + t);
  }

  private static MockMvc mvc(WebApplicationContext ctx) {
    return MockMvcBuilders.webAppContextSetup(ctx)
        .apply(springSecurity())
        .addFilters(ctx.getBean(CorrelationIdFilter.class))
        .build();
  }

  private static String tok(String role, boolean mfa) throws Exception {
    return sign(K1, ISS, AUD, List.of(role), mfa, 300);
  }

  private static String prob(MockMvc mvc, String path, String tok, int st, String code)
      throws Exception {
    var req = tok == null ? get(path) : bearer(path, tok);
    String body =
        mvc.perform(req)
            .andExpect(status().is(st))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value(code))
            .andReturn()
            .getResponse()
            .getContentAsString();
    C.assertValid("http/problem-detail.schema.json", body);
    return body;
  }

  private static String sign(
      RSAKey k, String iss, String aud, List<String> roles, Boolean mfa, long ttl)
      throws Exception {
    Instant now = Instant.now();
    var b =
        new JWTClaimsSet.Builder()
            .subject(UID.toString())
            .issuer(iss)
            .audience(aud)
            .issueTime(Date.from(now.minusSeconds(10)))
            .expirationTime(Date.from(now.plusSeconds(ttl)))
            .jwtID(UUID.randomUUID().toString());
    if (roles != null) b.claim("roles", roles);
    if (mfa != null) b.claim("mfa", mfa);
    var set = b.build();
    var jwt =
        new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(k.getKeyID()).build(), set);
    jwt.sign(new RSASSASigner(k.toRSAPrivateKey()));
    return jwt.serialize();
  }

  @Configuration
  @RestController
  static class TestApp {
    @Bean
    SecurityFilterChain chain(HttpSecurity http, PlatformSecurityConfigurer cfg) throws Exception {
      return cfg.configure(http)
          .authorizeHttpRequests(a ->
              a.requestMatchers("/public")
                  .permitAll()
                  .requestMatchers("/filter-admin")
                  .hasRole("ADMIN")
                  .anyRequest()
                  .authenticated())
          .build();
    }

    @GetMapping("/public")
    String pub() {
      return "ok";
    }

    @PostMapping("/me")
    Map<String, Object> me(CurrentUser u, Authentication a, @RequestBody Map<String, Object> b) {
      return Map.of(
          "id", u.id().toString(), "mfa", u.mfa(), "roles", a.getAuthorities().toString());
    }

    @GetMapping("/filter-admin")
    String filterAdmin() {
      return "admin";
    }

    @GetMapping("/method-admin")
    @PreAuthorize("hasRole('ADMIN')")
    String methodAdmin() {
      return "admin";
    }

    @GetMapping("/sensitive")
    @PreAuthorize("hasRole('DOCTOR')")
    @RequireMfa
    String sensitive() {
      return "ok";
    }

    @GetMapping("/items/{id}")
    String item(@PathVariable UUID id, @RequestParam String date) {
      return id + date;
    }
  }
}
