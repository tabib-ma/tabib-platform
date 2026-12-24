package com.teleconsult.auth.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.teleconsult.auth.keys.service.SigningKeyService;
import com.teleconsult.platform.security.PlatformSecurityConfigurer;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Securite d'auth-service : JWT stateless, routes publiques explicites, administration aux ADMIN.
 */
@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, PlatformSecurityConfigurer platformSecurity) throws Exception {
    return platformSecurity
        .configure(http)
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/.well-known/jwks.json", "/actuator/health/**")
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/mfa/verify",
                    "/api/auth/refresh")
                .permitAll()
                .requestMatchers("/api/admin/**")
                .hasRole("ADMIN")
                .anyRequest()
                .authenticated())
        .build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  JwtEncoder jwtEncoder(SigningKeyService signingKeyService) {
    return new NimbusJwtEncoder(signingKeyService.jwkSource());
  }

  @Bean
  JwtDecoder jwtDecoder(SigningKeyService signingKeyService, AuthProperties properties) {
    JWKSource<SecurityContext> source = signingKeyService.jwkSource();
    DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, source));
    NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
    decoder.setJwtValidator(accessTokenValidator(properties));
    return decoder;
  }

  /** Contrat : contracts/http/auth/jwt-claims.schema.json. Refuse aussi le jeton MFA temporaire. */
  private static OAuth2TokenValidator<Jwt> accessTokenValidator(AuthProperties properties) {
    return new DelegatingOAuth2TokenValidator<>(
        JwtValidators.createDefaultWithIssuer(properties.issuer()),
        new JwtClaimValidator<List<String>>(
            "aud", aud -> aud != null && aud.contains(properties.audience())),
        new JwtClaimValidator<List<String>>("roles", roles -> roles != null && !roles.isEmpty()),
        new JwtClaimValidator<Boolean>("mfa", Objects::nonNull));
  }
}
