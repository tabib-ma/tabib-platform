package com.teleconsult.assistant.infrastructure.web;

import com.teleconsult.platform.security.PlatformSecurityConfigurer;
import com.teleconsult.platform.security.Role;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Rôles par route. Contrat : contracts/openapi/assistant-service.yaml. */
@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, PlatformSecurityConfigurer platform)
      throws Exception {
    return platform
        .configure(http)
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health/**")
                .permitAll()
                .requestMatchers("/api/assistant/**")
                .hasRole(Role.PATIENT.name())
                .anyRequest()
                .authenticated())
        .build();
  }
}
