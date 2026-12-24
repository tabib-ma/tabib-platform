package com.teleconsult.doctor.config;

import com.teleconsult.platform.security.PlatformSecurityConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Securite de doctor-service : JWT stateless, roles et erreurs RFC 9457. Contrats :
 * contracts/openapi/doctor-service.yaml, contracts/errors/common-errors.json.
 */
@Configuration
public class SecurityConfig {

  private static final String[] PUBLIC_GET = {"/api/doctors", "/api/doctors/*", "/api/specialties"};

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, PlatformSecurityConfigurer platformSecurity) throws Exception {
    return platformSecurity
        .configure(http)
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health/**")
                .permitAll()
                .requestMatchers("/api/doctors/me", "/api/doctors/me/**")
                .hasRole("DOCTOR")
                .requestMatchers("/api/admin/**")
                .hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, PUBLIC_GET)
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/doctors/*/slots")
                .permitAll()
                .anyRequest()
                .authenticated())
        .build();
  }
}
