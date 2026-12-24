package com.teleconsult.appointment;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AppointmentApplication {

  public static void main(String[] args) {
    SpringApplication.run(AppointmentApplication.class, args);
  }

  /** Horloge injectable (rappels, no-show, audit) ; figee dans les tests. */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
