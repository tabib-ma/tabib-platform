package com.teleconsult.appointment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Le domaine suit les contrats de contracts/ : codes d'erreur, types et statuts d'événements. */
class ContractConformityTest {

  private static final Path CONTRACTS = Path.of("..", "contracts");

  @Test
  void chaqueCodeDErreurEstAuCatalogueAvecLeMemeStatutHttp() throws IOException {
    String catalogue = Files.readString(CONTRACTS.resolve("errors/appointment-errors.json"));
    for (AppointmentErrorCode code : AppointmentErrorCode.values()) {
      Pattern entry =
          Pattern.compile(
              "\"code\":\\s*\"" + code.code() + "\",\\s*\"status\":\\s*" + code.httpStatus());
      assertThat(entry.matcher(catalogue).find()).as(code.code()).isTrue();
      assertThat(new AppointmentException(code, "test").errorCode()).isEqualTo(code);
    }
  }

  @Test
  void chaqueEvenementCorrespondAuContrat() throws IOException {
    String schema = Files.readString(CONTRACTS.resolve("events/appointment-event.schema.json"));
    Matcher pair =
        Pattern.compile(
                "\"eventType\": \\{\"const\": \"([A-Z_]+)\"}.*?\"status\": \\{\"const\":"
                    + " \"([A-Z_]+)\"}",
                Pattern.DOTALL)
            .matcher(schema);
    Map<String, String> expected = new HashMap<>();
    while (pair.find()) {
      expected.put(pair.group(1), pair.group(2));
    }

    Map<String, String> actual = new HashMap<>();
    for (Class<?> type : AppointmentEvent.class.getPermittedSubclasses()) {
      AppointmentEvent event = instantiate(type);
      actual.put(event.type(), event.status());
    }
    assertThat(actual).isEqualTo(expected).hasSize(8);
  }

  @Test
  void aucunEvenementNePorteDeDonneeDeSante() {
    for (Class<?> type : AppointmentEvent.class.getPermittedSubclasses()) {
      assertThat(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName))
          .as(type.getSimpleName())
          .containsExactly("appointmentId", "patientId", "doctorId", "startAt", "occurredAt");
    }
  }

  private static AppointmentEvent instantiate(Class<?> type) {
    try {
      return (AppointmentEvent)
          type.getDeclaredConstructors()[0].newInstance(
              UUID.randomUUID(),
              UUID.randomUUID(),
              UUID.randomUUID(),
              Instant.EPOCH,
              Instant.EPOCH);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }
}
