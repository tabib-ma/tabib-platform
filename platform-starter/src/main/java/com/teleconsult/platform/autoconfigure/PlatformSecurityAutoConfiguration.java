package com.teleconsult.platform.autoconfigure;

import com.teleconsult.platform.correlation.CorrelationIdFilter;
import com.teleconsult.platform.security.CurrentUser;
import com.teleconsult.platform.security.JwksCache;
import com.teleconsult.platform.security.PlatformSecurityConfigurer;
import com.teleconsult.platform.security.PlatformSecurityProperties;
import com.teleconsult.platform.security.RequireMfa;
import com.teleconsult.platform.security.Role;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.Pointcuts;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.AuthorizationInterceptorsOrder;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sécurité JWT RS256, CurrentUser, ROLE_*, MFA et erreurs 401/403 RFC 9457 (servlet uniquement,
 * aucun SecurityFilterChain). Contrats : contracts/http/auth/jwt-claims.schema.json,
 * contracts/http/auth/jwks.schema.json, contracts/http/problem-detail.schema.json,
 * contracts/errors/common-errors.json.
 */
@AutoConfiguration(
    beforeName = {
      "org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration",
      "org.springframework.boot.security.oauth2.server.resource.autoconfigure.web.OAuth2ResourceServerWebSecurityAutoConfiguration"
    })
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnClass({SecurityFilterChain.class, JwtDecoder.class})
@EnableConfigurationProperties(PlatformSecurityProperties.class)
@EnableMethodSecurity
public class PlatformSecurityAutoConfiguration implements WebMvcConfigurer {
  private static final Logger LOG =
      LoggerFactory.getLogger(PlatformSecurityAutoConfiguration.class);
  private static final AuthorizationResult MFA_DENIED = () -> false;

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri")
  JwksCache jwksCache(
      @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") URI uri,
      PlatformSecurityProperties p) {
    return new JwksCache(uri, p.jwksCacheTtl());
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnBean(JwksCache.class)
  JwtDecoder jwtDecoder(JwksCache cache, PlatformSecurityProperties p) {
    var dec = NimbusJwtDecoder.withJwkSource(cache).jwsAlgorithm(SignatureAlgorithm.RS256).build();
    dec.setJwtValidator(validator(p.issuer(), p.audience()));
    return dec;
  }

  @Bean
  @ConditionalOnMissingBean
  JwtAuthenticationConverter jwtAuthenticationConverter() {
    var c = new JwtAuthenticationConverter();
    c.setJwtGrantedAuthoritiesConverter(j ->
        roles(j).stream()
            .map(r -> (GrantedAuthority) new SimpleGrantedAuthority(r.authority()))
            .toList());
    return c;
  }

  @Bean
  @ConditionalOnMissingBean
  AuthenticationEntryPoint entryPoint(ObjectProvider<JsonMapper> json) {
    var m = json.getIfAvailable(JsonMapper::new);
    return (req, res, ex) -> writeProblem(m, res, ex);
  }

  @Bean
  @ConditionalOnMissingBean
  AccessDeniedHandler deniedHandler(ObjectProvider<JsonMapper> json) {
    var m = json.getIfAvailable(JsonMapper::new);
    return (req, res, ex) -> writeProblem(m, res, ex);
  }

  @Bean
  @ConditionalOnMissingBean
  PlatformSecurityConfigurer securityConfigurer(
      JwtAuthenticationConverter c, AuthenticationEntryPoint e, AccessDeniedHandler d) {
    return new PlatformSecurityConfigurer(c, e, d);
  }

  @Bean
  @org.springframework.context.annotation.Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(name = "requireMfaAdvisor")
  Advisor requireMfaAdvisor(PlatformSecurityProperties p) {
    var pc =
        Pointcuts.union(
            new AnnotationMatchingPointcut(RequireMfa.class, true),
            new AnnotationMatchingPointcut(null, RequireMfa.class, true));
    var i =
        new AuthorizationManagerBeforeMethodInterceptor(
            pc,
            (s, c) -> {
              Authentication a = s.get();
              if (anon(a)) return new AuthorizationDecision(false);
              return !p.mfaRequired() || mfa(a) ? new AuthorizationDecision(true) : MFA_DENIED;
            });
    i.setOrder(AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder() + 1);
    return i;
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> rs) {
    rs.add(
        new HandlerMethodArgumentResolver() {
          @Override
          public boolean supportsParameter(MethodParameter p) {
            return CurrentUser.class.isAssignableFrom(p.getParameterType());
          }

          @Override
          public Object resolveArgument(
              MethodParameter p,
              ModelAndViewContainer m,
              NativeWebRequest r,
              WebDataBinderFactory b) {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (anon(a)) throw new AuthenticationCredentialsNotFoundException("Non authentifié");
            if (a.getPrincipal() instanceof CurrentUser u) return u;
            Jwt j = (Jwt) a.getPrincipal();
            return new CurrentUser(UUID.fromString(j.getSubject()), roles(j), mfa(a));
          }
        });
  }

  private static OAuth2TokenValidator<Jwt> validator(String iss, String aud) {
    var base = JwtValidators.createDefaultWithIssuer(iss);
    return jwt -> {
      var res = base.validate(jwt);
      if (res.hasErrors()) return res;
      if (jwt.getExpiresAt() == null
          || jwt.getAudience() == null
          || !jwt.getAudience().contains(aud)) return fail("exp/aud");
      try {
        UUID.fromString(jwt.getSubject());
      } catch (IllegalArgumentException | NullPointerException e) {
        return fail("sub");
      }
      return !roles(jwt).isEmpty() && jwt.getClaim("mfa") instanceof Boolean
          ? OAuth2TokenValidatorResult.success()
          : fail("roles/mfa");
    };
  }

  private static void writeProblem(JsonMapper json, HttpServletResponse res, Exception ex)
      throws IOException {
    boolean denied = ex instanceof AccessDeniedException;
    boolean needMfa =
        ex instanceof AuthorizationDeniedException d && d.getAuthorizationResult() == MFA_DENIED;
    HttpStatus st = denied ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED;
    String code =
        !denied ? "COMMON_UNAUTHORIZED" : needMfa ? "COMMON_MFA_REQUIRED" : "COMMON_FORBIDDEN";
    LOG.warn("Erreur {}", code);
    res.setStatus(st.value());
    res.setCharacterEncoding("UTF-8");
    res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    Map<String, Object> body =
        new HashMap<>(
            Map.of(
                "type",
                "about:blank",
                "title",
                st.getReasonPhrase(),
                "status",
                st.value(),
                "detail",
                needMfa ? "MFA requise." : denied ? "Accès refusé." : "Non authentifié.",
                "code",
                code,
                "timestamp",
                Instant.now().toString()));
    body.put("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
    json.writeValue(res.getWriter(), body);
  }

  private static boolean anon(Authentication a) {
    return a == null
        || !a.isAuthenticated()
        || !(a.getPrincipal() instanceof Jwt || a.getPrincipal() instanceof CurrentUser);
  }

  private static boolean mfa(Authentication a) {
    return a.getPrincipal() instanceof CurrentUser u
        ? u.mfa()
        : Boolean.TRUE.equals(((Jwt) a.getPrincipal()).getClaim("mfa"));
  }

  private static Set<Role> roles(Jwt jwt) {
    if (!(jwt.getClaim("roles") instanceof Collection<?> raw) || raw.isEmpty()) return Set.of();
    Set<Role> out = EnumSet.noneOf(Role.class);
    try {
      for (Object item : raw) out.add(Role.valueOf((String) item));
      return out;
    } catch (ClassCastException | IllegalArgumentException | NullPointerException e) {
      return Set.of();
    }
  }

  private static OAuth2TokenValidatorResult fail(String claim) {
    return OAuth2TokenValidatorResult.failure(
        new OAuth2Error("invalid_token", claim + " invalide", null));
  }
}
