package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.UserAccount;

/** Compte vers USER_STATUS_CHANGED. Contrat : contracts/events/user-event.schema.json. */
final class UserStatusEventMapper extends UserEventMapper {

  @Override
  public String eventType(UserAccount user) {
    return "USER_STATUS_CHANGED";
  }
}
