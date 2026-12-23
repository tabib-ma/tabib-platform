package com.teleconsult.assistant.infrastructure.doctor;

import com.teleconsult.assistant.domain.port.DoctorDirectoryPort;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Adaptateur vers doctor-service : recupere les fiches des medecins verifies d'une specialite. */
@Component
class DoctorDirectoryAdapter implements DoctorDirectoryPort {

  private static final ParameterizedTypeReference<Map<String, Object>> PAGE =
      new ParameterizedTypeReference<>() {};

  private final RestClient client;

  DoctorDirectoryAdapter(
      @Value("${tabib.doctor-service.base-url:http://doctor-service:8080}") String baseUrl) {
    this.client = RestClient.builder().baseUrl(baseUrl).build();
  }

  @Override
  public List<Object> findVerified(String specialtyCode, int limit) {
    try {
      Map<String, Object> page =
          client
              .get()
              .uri("/api/doctors?specialty={code}&size={size}", specialtyCode, limit)
              .retrieve()
              .body(PAGE);
      if (page == null || !(page.get("content") instanceof List<?> content)) {
        return List.of();
      }
      return List.copyOf(content);
    } catch (RestClientException networkError) {
      return List.of();
    }
  }
}
