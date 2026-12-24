package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.appointment.domain.port.DoctorDirectoryPort;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Lit le profil public d'un medecin (/api/doctors/{id}) pour en extraire le nom affiche. Contrat :
 * contracts/http/doctor/doctor-profile.schema.json. En cas d'erreur ou de medecin inconnu, renvoie
 * vide : l'affichage degrade sans jamais faire echouer une lecture de rendez-vous.
 */
@Component
class DoctorDirectoryAdapter implements DoctorDirectoryPort {

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

  private final RestClient client;

  DoctorDirectoryAdapter(
      @Value("${tabib.doctor-service.base-url:http://doctor-service:8080}") String baseUrl) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requests.setReadTimeout(READ_TIMEOUT);
    this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
  }

  @Override
  public Optional<String> displayName(UUID doctorId) {
    try {
      DoctorProfile profile =
          client.get().uri("/api/doctors/{id}", doctorId).retrieve().body(DoctorProfile.class);
      return Optional.ofNullable(profile).map(DoctorProfile::displayName).filter(n -> !n.isBlank());
    } catch (RestClientException unavailableOrUnknown) {
      return Optional.empty();
    }
  }

  private record DoctorProfile(String displayName) {}
}
