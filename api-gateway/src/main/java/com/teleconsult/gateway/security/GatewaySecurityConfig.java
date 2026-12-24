package com.teleconsult.gateway.security;

import com.teleconsult.gateway.error.GatewayErrorHandler;
import com.teleconsult.platform.security.PlatformSecurityProperties;
import com.teleconsult.platform.security.Role;
import java.net.URI;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import reactor.core.publisher.Flux;

/**
 * Sécurité WebFlux JWT RS256, routes publiques, rôles ADMIN et CORS. Contrats :
 * contracts/http/auth/jwt-claims.schema.json, jwks.schema.json, problem-detail.schema.json,
 * contracts/errors/common-errors.json.
 */
@Configuration
@EnableWebFluxSecurity
@EnableConfigurationProperties(PlatformSecurityProperties.class)
public class GatewaySecurityConfig {
  private static final String[] PUBLIC_POST = {
    "/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/mfa/verify"
  };
  private static final String[] PUBLIC_GET = {
    "/.well-known/jwks.json",
    "/api/specialties",
    "/api/doctors",
    "/api/doctors/{id}",
    "/api/doctors/{id}/slots",
    "/api/doctors/{id}/booked-slots",
    "/actuator/health",
    "/actuator/health/**"
  };

  @Bean
  JwksCache jwksCache(
      @Value(
              "${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:http://auth-service:8080/.well-known/jwks.json}")
          URI jwkSetUri,
      PlatformSecurityProperties properties) {
    return new JwksCache(jwkSetUri, properties.jwksCacheTtl());
  }

  @Bean
  ReactiveJwtDecoder reactiveJwtDecoder(JwksCache cache, PlatformSecurityProperties properties) {
    var decoder =
        NimbusReactiveJwtDecoder.withJwkSource(cache::selectKeys)
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .build();
    decoder.setJwtValidator(claimsValidator(properties.issuer(), properties.audience()));
    return decoder;
  }

  @Bean
  SecurityWebFilterChain securityWebFilterChain(
      ServerHttpSecurity http,
      ReactiveJwtDecoder decoder,
      GatewayErrorHandler errorHandler,
      @Value("${tabib.gateway.cors.allowed-origin:http://localhost:5173}") String allowedOrigin) {
    var converter = new ReactiveJwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(jwt ->
        Flux.fromIterable(extractRoles(jwt))
            .map(role -> new SimpleGrantedAuthority(role.authority())));
    ServerAuthenticationEntryPoint unauthorized =
        (exchange, error) ->
            errorHandler.writeProblem(
                exchange, HttpStatus.UNAUTHORIZED, "COMMON_UNAUTHORIZED", "Non authentifié.");
    ServerAccessDeniedHandler forbidden =
        (exchange, error) ->
            errorHandler.writeProblem(
                exchange, HttpStatus.FORBIDDEN, "COMMON_FORBIDDEN", "Accès refusé.");
    var cors = corsConfig(allowedOrigin);
    return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .cors(spec -> spec.configurationSource(request -> cors))
        .authorizeExchange(exchanges ->
            exchanges
                .pathMatchers("/api/doctors/me", "/api/doctors/me/**")
                .authenticated()
                .pathMatchers(HttpMethod.POST, PUBLIC_POST)
                .permitAll()
                .pathMatchers(HttpMethod.GET, PUBLIC_GET)
                .permitAll()
                .pathMatchers("/api/admin/**")
                .hasRole(Role.ADMIN.name())
                .anyExchange()
                .authenticated())
        .oauth2ResourceServer(oauth2 ->
            oauth2
                .jwt(jwt -> jwt.jwtDecoder(decoder).jwtAuthenticationConverter(converter))
                .authenticationEntryPoint(unauthorized)
                .accessDeniedHandler(forbidden))
        .exceptionHandling(exceptions ->
            exceptions.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
        .build();
  }

  private static CorsConfiguration corsConfig(String allowedOrigin) {
    var config = new CorsConfiguration();
    config.setAllowedOrigins(List.of(allowedOrigin.trim()));
    config.setAllowCredentials(true);
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("*"));
    config.setExposedHeaders(List.of("X-Correlation-Id", "Location", "ETag", "Retry-After"));
    config.setMaxAge(3600L);
    return config;
  }

  private static OAuth2TokenValidator<Jwt> claimsValidator(String issuer, String audience) {
    var baseValidator = JwtValidators.createDefaultWithIssuer(issuer);
    return jwt -> {
      var result = baseValidator.validate(jwt);
      if (result.hasErrors()) return result;
      var audiences = jwt.getAudience();
      if (jwt.getExpiresAt() == null || audiences == null || !audiences.contains(audience)) {
        return invalidClaim("exp/aud");
      }
      try {
        UUID.fromString(jwt.getSubject());
      } catch (IllegalArgumentException | NullPointerException exception) {
        return invalidClaim("sub");
      }
      boolean valid = !extractRoles(jwt).isEmpty() && jwt.getClaim("mfa") instanceof Boolean;
      return valid ? OAuth2TokenValidatorResult.success() : invalidClaim("roles/mfa");
    };
  }

  private static Set<Role> extractRoles(Jwt jwt) {
    if (!(jwt.getClaim("roles") instanceof Collection<?> rawRoles) || rawRoles.isEmpty())
      return Set.of();
    Set<Role> roles = EnumSet.noneOf(Role.class);
    try {
      for (Object item : rawRoles) roles.add(Role.valueOf((String) item));
      return roles;
    } catch (ClassCastException | IllegalArgumentException | NullPointerException exception) {
      return Set.of();
    }
  }

  private static OAuth2TokenValidatorResult invalidClaim(String claimName) {
    return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", claimName, null));
  }
}
