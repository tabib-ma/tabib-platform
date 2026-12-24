package com.teleconsult.appointment.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les taches periodiques et fournit l'horloge injectable (testable). */
@Configuration
@EnableScheduling
class SchedulingConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
