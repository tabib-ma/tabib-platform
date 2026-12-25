package com.teleconsult.assistant.infrastructure.doctor;

import com.teleconsult.assistant.domain.exception.AssistantErrorCode;
import com.teleconsult.assistant.domain.exception.AssistantException;
import com.teleconsult.assistant.domain.model.DoctorCard;
import com.teleconsult.assistant.domain.port.DoctorSearchPort;
import java.time.Duration;
import java.util.List;
import org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Lit les spécialités et les médecins de doctor-service, trouvé par Eureka. Contrats :
 * contracts/http/doctor/specialty.schema.json et doctor-page.schema.json.
 */
@Component
class HttpDoctorSearchAdapter implements DoctorSearchPort {

  /** Nom du service dans Eureka, pas une adresse. */
  private static final String SERVICE = "http://doctor-service";

  private final RestClient client;

  HttpDoctorSearchAdapter(DeferringLoadBalancerInterceptor eureka) {
    SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
    requests.setConnectTimeout(Duration.ofSeconds(2));
    requests.setReadTimeout(Duration.ofSeconds(3));
    this.client =
        RestClient.builder()
            .baseUrl(SERVICE)
            .requestFactory(requests)
            .requestInterceptor(eureka)
            .build();
  }

  @Override
  public List<DoctorCard.Specialty> activeSpecialties() {
    return List.of(get(DoctorCard.Specialty[].class, "/api/specialties"));
  }

  @Override
  public List<DoctorCard> verifiedDoctors(String specialtyCode, int limit) {
    String uri = "/api/doctors?specialty={code}&size={limit}";
    return get(DoctorPage.class, uri, specialtyCode, limit).content();
  }

  private <T> T get(Class<T> type, String uri, Object... variables) {
    try {
      return client.get().uri(uri, variables).retrieve().requiredBody(type);
    } catch (RestClientException | IllegalStateException ex) {
      // IllegalStateException : corps vide, ou aucune instance dans Eureka.
      throw new AssistantException(
          AssistantErrorCode.UNAVAILABLE,
          "doctor-service injoignable ou illisible (" + ex.getClass().getSimpleName() + ").");
    }
  }

  /** Seul le contenu de la page est lu ; une page sans contenu est illisible. */
  private record DoctorPage(List<DoctorCard> content) {
    DoctorPage {
      content = List.copyOf(content);
    }
  }
}
