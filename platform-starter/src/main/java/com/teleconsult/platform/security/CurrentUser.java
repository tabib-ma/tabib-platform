package com.teleconsult.platform.security;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Identité issue du JWT (sub, roles, mfa). Contrat : contracts/http/auth/jwt-claims.schema.json.
 */
public record CurrentUser(UUID id, Set<Role> roles, boolean mfa) {
  public CurrentUser {
    Objects.requireNonNull(id, "id");
    roles = Set.copyOf(Objects.requireNonNull(roles, "roles"));
  }

  public boolean hasRole(Role role) {
    return roles.contains(role);
  }
}
