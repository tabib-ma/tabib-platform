package com.teleconsult.notification.infrastructure.messaging;

import com.teleconsult.notification.application.command.TemplateFactory;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

/** Charge contracts/notification/event-mapping.json, embarqué au build. */
@Configuration
class EventMappingConfiguration {

  @Bean
  TemplateFactory templateFactory(JsonMapper json) throws IOException {
    try (var mapping =
        new ClassPathResource("contracts/notification/event-mapping.json").getInputStream()) {
      return json.readValue(mapping, TemplateFactory.class);
    }
  }
}
