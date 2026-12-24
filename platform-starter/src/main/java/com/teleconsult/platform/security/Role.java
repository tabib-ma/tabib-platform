package com.teleconsult.platform.security;

/** Rôles du claim roles. Contrat : contracts/http/auth/jwt-claims.schema.json. */
public enum Role {
  PATIENT,
  DOCTOR,
  ADMIN;

  public String authority() {
    return "ROLE_" + name();
  }
}
