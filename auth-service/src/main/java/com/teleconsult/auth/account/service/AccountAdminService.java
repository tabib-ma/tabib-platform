package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administration des comptes : liste et statut. Ne crée aucun compte, ne change aucun rôle. */
@Service
public class AccountAdminService {

  /** L'id départage les comptes créés au même instant : pagination stable. */
  private static final Sort NEWEST_FIRST = Sort.by("createdAt").descending().and(Sort.by("id"));

  private static final UserStatusEventMapper STATUS_CHANGED = new UserStatusEventMapper();

  private final UserAccountRepository repository;
  private final OutboxEventPublisher events;

  public AccountAdminService(UserAccountRepository repository, OutboxEventPublisher events) {
    this.repository = repository;
    this.events = events;
  }

  /** Page de comptes, du plus récent au plus ancien ; un filtre null est ignoré. */
  @Transactional(readOnly = true)
  public Page<UserProfileResponse> list(Role role, UserStatus status, int page, int size) {
    return repository
        .search(role, status, PageRequest.of(page, size, NEWEST_FIRST))
        .map(UserProfileResponse::from);
  }

  /** Change le statut et publie USER_STATUS_CHANGED ; le statut courant ne publie rien. */
  @Transactional
  public UserProfileResponse changeStatus(UUID adminId, UUID userId, UserStatus status) {
    if (status == UserStatus.DISABLED && adminId.equals(userId)) {
      throw new AuthException(
          AuthErrorCode.CANNOT_DISABLE_SELF, "Un admin ne peut pas se desactiver lui-meme.");
    }
    UserAccount user =
        repository
            .findById(userId)
            .orElseThrow(
                () -> new AuthException(AuthErrorCode.USER_NOT_FOUND, "Utilisateur inconnu."));
    if (user.status() != status) {
      user.changeStatus(status);
      events.publish(STATUS_CHANGED, user);
    }
    return UserProfileResponse.from(user);
  }
}
