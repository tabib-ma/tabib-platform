package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.appointment.domain.port.DoctorDirectoryPort;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Lit le profil public d'un médecin (/api/doctors/{id}) pour en extraire le nom affiché. Contrat :
 * contracts/http/doctor/doctor-profile.schema.json. Quand doctor-service ne répond pas, les appels
 * cessent le temps d'une pause : sinon chaque liste attendrait le délai maximal pour rien.
 */
@Component
class DoctorDirectoryAdapter implements DoctorDirectoryPort {

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

  /** Courte : un seul silence suffit à la déclencher, même un simple ralentissement passager. */
  private static final Duration PAUSE = Duration.ofSeconds(10);

  /** Fin de la pause en cours ; null tant que doctor-service répond. */
  private final AtomicReference<Instant> pauseEnd = new AtomicReference<>();

  private final RestClient client;
  private final Clock clock;

  DoctorDirectoryAdapter(
      @Value("${tabib.doctor-service.base-url:http://doctor-service:8080}") String baseUrl,
      Clock clock) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requests.setReadTimeout(READ_TIMEOUT);
    this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    this.clock = clock;
  }

  @Override
  public Optional<String> displayName(UUID doctorId) {
    if (isPaused()) {
      throw new DoctorServiceException("doctor-service en pause après une panne");
    }
    try {
      Optional<String> name = readName(doctorId);
      pauseEnd.set(null);
      return name;
    } catch (RestClientException ex) {
      pauseEnd.set(isOutage(ex) ? clock.instant().plus(PAUSE) : null);
      throw new DoctorServiceException(ex);
    }
  }

  private Optional<String> readName(UUID doctorId) {
    try {
      DoctorProfile profile =
          client.get().uri("/api/doctors/{id}", doctorId).retrieve().body(DoctorProfile.class);
      return Optional.ofNullable(profile).map(DoctorProfile::displayName).filter(n -> !n.isBlank());
    } catch (HttpClientErrorException.NotFound unknownDoctor) {
      return Optional.empty();
    }
  }

  /** Une fois la pause finie, un seul appel teste la reprise ; les autres restent en pause. */
  private boolean isPaused() {
    Instant end = pauseEnd.get();
    Instant now = clock.instant();
    return end != null && (now.isBefore(end) || !pauseEnd.compareAndSet(end, now.plus(PAUSE)));
  }

  /** Un silence ou un 503 vaut pour tout le service ; une autre erreur, pour ce seul médecin. */
  private static boolean isOutage(RestClientException ex) {
    return ex instanceof HttpServerErrorException.ServiceUnavailable
        || !(ex instanceof RestClientResponseException);
  }

  private record DoctorProfile(String displayName) {}
}
