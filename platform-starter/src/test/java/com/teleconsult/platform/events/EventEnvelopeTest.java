package com.teleconsult.platform.events;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventEnvelopeTest {

  @Test
  void refuseUneVersionInferieureAUn() {
    assertThatThrownBy(
            () ->
                new EventEnvelope<>(
                    UUID.randomUUID(),
                    "APPOINTMENT_CREATED",
                    0,
                    Instant.now(),
                    "appointment-service",
                    "123",
                    null,
                    null,
                    "payload"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refuseUnPayloadAbsent() {
    assertThatThrownBy(
            () ->
                new EventEnvelope<>(
                    UUID.randomUUID(),
                    "APPOINTMENT_CREATED",
                    1,
                    Instant.now(),
                    "appointment-service",
                    "123",
                    null,
                    null,
                    null))
        .isInstanceOf(NullPointerException.class);
  }
}
