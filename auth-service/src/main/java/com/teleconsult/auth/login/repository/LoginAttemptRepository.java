package com.teleconsult.auth.login.repository;

import com.teleconsult.auth.login.model.LoginAttempt;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acces aux tentatives de connexion. */
public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, UUID> {

  @Query(
      """
      select count(a) from LoginAttempt a
      where a.email = :email and a.successful = false and a.createdAt > :since
      """)
  long countRecentFailures(@Param("email") String email, @Param("since") Instant since);
}
