package com.teleconsult.appointment.infrastructure.web;

import com.teleconsult.platform.security.PlatformSecurityConfigurer;
import com.teleconsult.platform.security.Role;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Rôles par route. Contrat : contracts/openapi/appointment-service.yaml. */
@Configuration
public class SecurityConfig {

  private static final String[] DOCTOR_ACTIONS = {
    "/api/appointments/*/confirm",
    "/api/appointments/*/reject",
    "/api/appointments/*/consultation/start",
    "/api/appointments/*/consultation/end"
  };

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, PlatformSecurityConfigurer platform)
      throws Exception {
    return platform
        .configure(http)
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health/**")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/doctors/*/booked-slots")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/appointments")
                .hasRole(Role.PATIENT.name())
                .requestMatchers(DOCTOR_ACTIONS)
                .hasRole(Role.DOCTOR.name())
                .requestMatchers("/api/admin/**")
                .hasRole(Role.ADMIN.name())
                .anyRequest()
                .authenticated())
        .build();
  }
}
