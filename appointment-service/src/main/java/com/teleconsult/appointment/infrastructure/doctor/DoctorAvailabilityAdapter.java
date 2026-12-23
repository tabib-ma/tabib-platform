package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.appointment.domain.model.TimeSlot;
import com.teleconsult.appointment.domain.port.DoctorAvailabilityPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Adaptateur vers doctor-service : resout le creneau theorique via l'API des disponibilites. */
@Component
class DoctorAvailabilityAdapter implements DoctorAvailabilityPort {

  private final RestClient client;

  DoctorAvailabilityAdapter(
      @Value("${tabib.doctor-service.base-url:http://doctor-service:8080}") String baseUrl) {
    this.client = RestClient.builder().baseUrl(baseUrl).build();
  }

  @Override
  public Optional<TimeSlot> bookableSlot(UUID doctorId, Instant startAt) {
    String path = "/api/doctors/" + doctorId + "/slots?from={from}&to={to}";
    AvailableSlots response;
    try {
      response =
          client
              .get()
              .uri(path, startAt, startAt.plusSeconds(1))
              .retrieve()
              .body(AvailableSlots.class);
    } catch (RestClientException networkOrStatusError) {
      return Optional.empty();
    }
    if (response == null || response.slots() == null) {
      return Optional.empty();
    }
    return response.slots().stream()
        .filter(slot -> startAt.equals(slot.startAt()))
        .map(slot -> new TimeSlot(slot.startAt(), slot.endAt()))
        .findFirst();
  }

  private record AvailableSlots(List<Slot> slots) {}

  private record Slot(Instant startAt, Instant endAt) {}
}
