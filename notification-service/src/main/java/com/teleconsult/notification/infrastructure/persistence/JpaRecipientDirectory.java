package com.teleconsult.notification.infrastructure.persistence;

import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class JpaRecipientDirectory implements RecipientDirectory {

  private final RecipientJpaRepository recipients;

  JpaRecipientDirectory(RecipientJpaRepository recipients) {
    this.recipients = recipients;
  }

  @Override
  public Optional<Recipient> find(UUID userId) {
    return recipients.findById(userId).map(RecipientJpaEntity::toDomain);
  }

  @Override
  public void upsert(Recipient recipient) {
    recipients.save(new RecipientJpaEntity(recipient));
  }
}
