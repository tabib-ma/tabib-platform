package com.teleconsult.doctor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Securite de doctor-service : lecture publique du catalogue, le reste authentifie. */
@Configuration
public class SecurityConfig {

  private static final String[] PUBLIC_GET = {"/api/doctors", "/api/doctors/*", "/api/specialties"};

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health/**")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/doctors/me")
                .authenticated()
                .requestMatchers(HttpMethod.GET, PUBLIC_GET)
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/doctors/*/slots")
                .permitAll()
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
    return http.build();
  }
}
