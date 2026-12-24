package com.teleconsult.notification.infrastructure.persistence;

import com.teleconsult.notification.domain.model.Recipient;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "recipients")
class RecipientJpaEntity {

  @Id private UUID userId;
  private String displayName;
  private String email;
  private boolean active;

  protected RecipientJpaEntity() {}

  RecipientJpaEntity(Recipient recipient) {
    userId = recipient.userId();
    displayName = recipient.displayName();
    email = recipient.email();
    active = recipient.active();
  }

  Recipient toDomain() {
    return new Recipient(userId, displayName, email, active);
  }
}
