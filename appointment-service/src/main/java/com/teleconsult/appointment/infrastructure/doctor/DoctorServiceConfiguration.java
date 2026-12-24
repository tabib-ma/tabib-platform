package com.teleconsult.appointment.infrastructure.doctor;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Client HTTP de doctor-service, commun aux adaptateurs de ce package. */
@Configuration
class DoctorServiceConfiguration {

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

  /** L'adresse n'a pas de valeur de secours : sans elle, le service refuse de démarrer. */
  @Bean
  RestClient doctorServiceClient(@Value("${tabib.doctor-service.base-url:}") String baseUrl) {
    if (!baseUrl.matches("https?://.+")) {
      throw new IllegalStateException(
          "TABIB_DOCTORSERVICE_BASEURL absente ou sans http(s):// : voir .env.example");
    }
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requests.setReadTimeout(READ_TIMEOUT);
    return RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
  }
}
