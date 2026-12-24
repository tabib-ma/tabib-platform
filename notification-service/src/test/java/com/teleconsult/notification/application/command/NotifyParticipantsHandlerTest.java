package com.teleconsult.notification.application.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.event.UserEventView;
import com.teleconsult.notification.domain.exception.NotificationErrorCode;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.notification.domain.model.Notification;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.port.NotificationRepository;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

/** Contrat : contracts/notification/event-mapping.json, lu directement par les tests. */
class NotifyParticipantsHandlerTest {

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();

  private final Directory directory = new Directory();
  private final Store store = new Store();
  private NotifyParticipantsHandler handler;

  @BeforeEach
  void setUp() {
    var contract =
        ContractSchemaValidator.create()
            .contractsDirectory()
            .resolve("notification/event-mapping.json");
    var templates = new JsonMapper().readValue(contract.toFile(), TemplateFactory.class);
    handler = new NotifyParticipantsHandler(templates, directory, store);
    directory.upsert(new Recipient(PATIENT, "Youssef Benali", "patient@example.ma", true));
    directory.upsert(new Recipient(DOCTOR, "Amina Idrissi", "medecin@example.ma", true));
  }

  @ParameterizedTest
  @CsvSource({
    "APPOINTMENT_CREATED,appointment-requested,true",
    "APPOINTMENT_CONFIRMED,appointment-confirmed,false",
    "APPOINTMENT_REJECTED,appointment-rejected,false",
    "APPOINTMENT_CANCELLED,appointment-cancelled,true",
    "APPOINTMENT_REMINDER_DUE,appointment-reminder,true"
  })
  void appliqueLaCorrespondanceDuContrat(String type, String template, boolean doctorToo) {
    handler.handle(appointment(type, DOCTOR));

    assertThat(store.rows.values())
        .allSatisfy(n -> assertThat(n.template().toString()).isEqualTo(template))
        .extracting(Notification::recipientId)
        .containsExactlyInAnyOrder(doctorToo ? new UUID[] {PATIENT, DOCTOR} : new UUID[] {PATIENT});
  }

  @ParameterizedTest
  @CsvSource({"CONSULTATION_STARTED", "CONSULTATION_COMPLETED", "APPOINTMENT_NO_SHOW"})
  void ignoreUnEvenementHorsCorrespondance(String type) {
    handler.handle(appointment(type, DOCTOR));
    assertThat(store.rows).isEmpty();
  }

  @Test
  void neCreeRienDePlusAuRejeu() {
    AppointmentEventView event = appointment("APPOINTMENT_CREATED", DOCTOR);
    handler.handle(event);
    handler.handle(event);
    assertThat(store.rows).hasSize(2);
  }

  @Test
  void souhaiteLaBienvenueSeulementALInscription() {
    handler.handle(user("USER_UPDATED"));
    assertThat(store.rows).isEmpty();
    handler.handle(user("USER_REGISTERED"));
    assertThat(store.rows.values())
        .singleElement()
        .satisfies(n -> assertThat(n.template().toString()).isEqualTo("welcome"));
  }

  @Test
  void refuseUnDestinataireInconnuSansRienCreer() {
    assertThatThrownBy(() -> handler.handle(appointment("APPOINTMENT_CREATED", UUID.randomUUID())))
        .isInstanceOfSatisfying(
            NotificationException.class,
            e -> assertThat(e.errorCode()).isEqualTo(NotificationErrorCode.RECIPIENT_NOT_FOUND));
    assertThat(store.rows).isEmpty();
  }

  private static UserEventView user(String type) {
    return new UserEventView(
        UUID.randomUUID(), type, PATIENT, "patient@example.ma", "Youssef Benali", true);
  }

  private static AppointmentEventView appointment(String type, UUID doctorId) {
    Instant start = Instant.parse("2027-01-15T09:30:00Z");
    return new AppointmentEventView(
        UUID.randomUUID(), type, UUID.randomUUID(), PATIENT, doctorId, start, "CONFIRMED");
  }

  private static final class Directory implements RecipientDirectory {
    private final Map<UUID, Recipient> rows = new HashMap<>();

    @Override
    public Optional<Recipient> find(UUID userId) {
      return Optional.ofNullable(rows.get(userId));
    }

    @Override
    public void upsert(Recipient recipient) {
      rows.put(recipient.userId(), recipient);
    }
  }

  private static final class Store implements NotificationRepository {
    private final Map<UUID, Notification> rows = new LinkedHashMap<>();

    @Override
    public boolean existsFor(UUID eventId, UUID recipientId) {
      return rows.values().stream()
          .anyMatch(n -> n.eventId().equals(eventId) && n.recipientId().equals(recipientId));
    }

    @Override
    public void save(Notification notification) {
      rows.put(notification.id(), notification);
    }
  }
}
