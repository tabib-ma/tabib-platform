package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import java.util.List;

/** Profil public d'un compte (GET /api/auth/me et lignes admin). Pas de telephone ni de hash. */
public record UserProfileResponse(
    String id,
    String email,
    String firstName,
    String lastName,
    List<String> roles,
    String status,
    boolean mfaEnabled,
    String createdAt) {

  /** Construit le profil a partir de l'entite. */
  public static UserProfileResponse from(UserAccount user) {
    List<String> roles = user.roles().stream().map(Role::name).sorted().toList();
    return new UserProfileResponse(
        user.id().toString(),
        user.email(),
        user.firstName(),
        user.lastName(),
        roles,
        user.status().name(),
        user.mfaEnabled(),
        user.createdAt().toString());
  }
}
