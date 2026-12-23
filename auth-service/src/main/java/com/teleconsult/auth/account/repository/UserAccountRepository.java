package com.teleconsult.auth.account.repository;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.model.UserStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acces aux comptes utilisateurs. */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

  Optional<UserAccount> findByEmail(String email);

  boolean existsByEmail(String email);

  @Query(
      """
      select distinct u from UserAccount u join u.roles r
      where (:role is null or r = :role) and (:status is null or u.status = :status)
      """)
  Page<UserAccount> search(
      @Param("role") Role role, @Param("status") UserStatus status, Pageable pageable);
}
