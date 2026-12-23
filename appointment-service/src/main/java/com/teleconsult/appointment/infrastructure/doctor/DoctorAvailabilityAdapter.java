package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.DoctorAvailabilityPort;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Demande à doctor-service le créneau théorique qui commence à startAt. Contrat :
 * contracts/http/doctor/available-slots.schema.json. Appel direct choisi pour le rendu, à la place
 * de la projection locale (ADR-28).
 */
@Component
class DoctorAvailabilityAdapter implements DoctorAvailabilityPort {

  /** Durée maximale d'un créneau au contrat : doctor-service ne rend que les créneaux entiers. */
  private static final Duration LONGEST_SLOT = Duration.ofMinutes(120);

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

  private final RestClient client;

  DoctorAvailabilityAdapter(
      @Value("${tabib.doctor-service.base-url:http://doctor-service:8080}") String baseUrl) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requests.setReadTimeout(READ_TIMEOUT);
    this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
  }

  @Override
  public Optional<TimeSlot> bookableSlot(UUID doctorId, Instant startAt) {
    try {
      AvailableSlots found =
          client
              .get()
              .uri(
                  "/api/doctors/{id}/slots?from={from}&to={to}",
                  doctorId,
                  startAt,
                  startAt.plus(LONGEST_SLOT))
              .retrieve()
              .body(AvailableSlots.class);
      if (found == null || found.slots() == null) {
        return Optional.empty();
      }
      return found.slots().stream()
          .filter(slot -> startAt.equals(slot.startAt()))
          .map(slot -> new TimeSlot(slot.startAt(), slot.endAt()))
          .findFirst();
    } catch (HttpClientErrorException.NotFound unknownDoctor) {
      return Optional.empty();
    } catch (RestClientException ex) {
      throw new DoctorServiceException(ex);
    }
  }

  private record AvailableSlots(List<Slot> slots) {}

  private record Slot(Instant startAt, Instant endAt) {}
}
