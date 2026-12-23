package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.platform.outbox.EventMapper;
import org.springframework.stereotype.Component;

/** Compte vers USER_REGISTERED. Contrat : contracts/events/user-event.schema.json. */
@Component
public class UserEventMapper implements EventMapper<UserAccount> {

  @Override
  public String topic(UserAccount user) {
    return "user-events";
  }

  @Override
  public String eventType(UserAccount user) {
    return "USER_REGISTERED";
  }

  @Override
  public String aggregateId(UserAccount user) {
    return user.id().toString();
  }

  @Override
  public Object payload(UserAccount user) {
    return new UserPayload(
        user.id().toString(),
        user.email(),
        "%s %s".formatted(user.firstName(), user.lastName()),
        user.roles().iterator().next().name(),
        user.status().name());
  }

  /** Payload du contrat : jamais de téléphone, de mot de passe ni de hash. */
  record UserPayload(String userId, String email, String displayName, String role, String status) {}
}
