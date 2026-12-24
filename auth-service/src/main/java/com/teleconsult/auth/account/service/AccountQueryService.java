package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lectures sur les comptes (profil courant). */
@Service
public class AccountQueryService {

  private final UserAccountRepository repository;

  public AccountQueryService(UserAccountRepository repository) {
    this.repository = repository;
  }

  /** Profil du compte d'identifiant donne. */
  @Transactional(readOnly = true)
  public UserProfileResponse profile(UUID userId) {
    return repository
        .findById(userId)
        .map(UserProfileResponse::from)
        .orElseThrow(() -> new AuthException(AuthErrorCode.USER_NOT_FOUND, "Utilisateur inconnu."));
  }
}
