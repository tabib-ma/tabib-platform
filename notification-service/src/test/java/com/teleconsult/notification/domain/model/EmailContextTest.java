package com.teleconsult.notification.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.exception.NotificationException;
import com.teleconsult.platform.contracts.ContractSchemaValidator;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.json.JsonMapper;

/** Contrat : contracts/notification/email-context.schema.json. */
class EmailContextTest {

  private static final Recipient TO =
      new Recipient(UUID.randomUUID(), "Youssef Benali", "y.benali@example.ma", true);

  @ParameterizedTest
  @EnumSource(TemplateName.class)
  void respecteLeSchema(TemplateName template) {
    Instant start = Instant.parse("2027-01-15T09:30:00Z");
    UUID id = UUID.randomUUID();
    var event = new AppointmentEventView(id, "X", id, id, id, start, "CONFIRMED");
    EmailContext context =
        template == TemplateName.WELCOME
            ? EmailContext.welcome(TO, "https://tabib.ma")
            : EmailContext.appointment(
                template, TO, event, "Amina Idrissi", "Africa/Casablanca", "https://tabib.ma");
    ContractSchemaValidator.create()
        .assertValid(
            "notification/email-context.schema.json", new JsonMapper().writeValueAsString(context));
  }

  @Test
  void uneNotificationTermineeNeChangePlus() {
    Notification sent = Notification.pending(UUID.randomUUID(), TO.userId(), TemplateName.WELCOME);
    sent.markSent(Instant.EPOCH);
    assertThat(sent.status()).isEqualTo(NotificationStatus.SENT);
    assertThatThrownBy(() -> sent.markFailed("X")).isInstanceOf(NotificationException.class);
  }
}
