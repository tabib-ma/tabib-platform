package com.teleconsult.notification.domain.port;

import com.teleconsult.notification.domain.model.Recipient;
import java.util.Optional;
import java.util.UUID;

/** Annuaire local des destinataires : aucun appel à auth-service. */
public interface RecipientDirectory {

  Optional<Recipient> find(UUID userId);

  void upsert(Recipient recipient);
}
