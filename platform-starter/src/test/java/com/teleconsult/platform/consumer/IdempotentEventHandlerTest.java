package com.teleconsult.platform.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.platform.events.EventEnvelope;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdempotentEventHandlerTest {

  @Test
  void traiteUnEvenementUneSeuleFois() {
    Set<UUID> memory = new HashSet<>();
    ProcessedEventRepository repo =
        new ProcessedEventRepository() {
          @Override
          public boolean exists(UUID eventId) {
            return memory.contains(eventId);
          }

          @Override
          public void markProcessed(UUID eventId) {
            memory.add(eventId);
          }
        };
    List<String> handled = new ArrayList<>();
    IdempotentEventHandler<String> handler =
        new IdempotentEventHandler<>(repo) {
          @Override
          protected void doHandle(EventEnvelope<String> envelope) {
            handled.add(envelope.payload());
          }
        };
    EventEnvelope<String> event =
        new EventEnvelope<>(UUID.randomUUID(), "T", 1, Instant.now(), "test", "1", null, null, "x");

    handler.handle(event);
    handler.handle(event);

    assertThat(handled).containsExactly("x");
  }
}
