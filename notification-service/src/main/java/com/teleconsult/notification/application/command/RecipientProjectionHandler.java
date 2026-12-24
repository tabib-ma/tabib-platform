package com.teleconsult.notification.application.command;

import com.teleconsult.notification.domain.event.UserEventView;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.port.RecipientDirectory;
import org.springframework.stereotype.Service;

/** Recopie chaque user-event dans l'annuaire local. */
@Service
public class RecipientProjectionHandler {

  private final RecipientDirectory directory;

  public RecipientProjectionHandler(RecipientDirectory directory) {
    this.directory = directory;
  }

  public void handle(UserEventView event) {
    directory.upsert(
        new Recipient(event.userId(), event.displayName(), event.email(), event.active()));
  }
}
