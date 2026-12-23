package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administration des comptes : liste filtrable et changement de statut. */
@Service
public class UserAdminService {

  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private final UserAccountRepository repository;

  public UserAdminService(UserAccountRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public UserPageResponse list(Role role, UserStatus status, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    Page<UserAccount> result = repository.search(role, status, PageRequest.of(safePage, safeSize));
    List<UserProfileResponse> content = result.map(UserProfileResponse::from).getContent();
    return new UserPageResponse(content, safePage, safeSize, result.getTotalElements());
  }

  @Transactional
  public void changeStatus(UUID callerId, UUID userId, UserStatus status) {
    if (status == UserStatus.DISABLED && userId.equals(callerId)) {
      throw new AuthException(
          AuthErrorCode.CANNOT_DISABLE_SELF, "Un administrateur ne peut pas se desactiver.");
    }
    UserAccount user = repository.findById(userId).orElseThrow(UserAdminService::notFound);
    user.changeStatus(status);
  }

  private static AuthException notFound() {
    return new AuthException(AuthErrorCode.USER_NOT_FOUND, "Utilisateur introuvable.");
  }
}
