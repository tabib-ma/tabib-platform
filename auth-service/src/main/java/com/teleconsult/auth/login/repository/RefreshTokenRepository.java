package com.teleconsult.auth.login.repository;

import com.teleconsult.auth.login.model.RefreshToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acces aux refresh tokens et aux familles. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

  Optional<RefreshToken> findByTokenHash(String tokenHash);

  @Modifying
  @Query("update RefreshToken t set t.revoked = true where t.familyId = :familyId")
  void revokeFamily(@Param("familyId") UUID familyId);

  @Modifying
  @Query("update RefreshToken t set t.revoked = true where t.userId = :userId")
  void revokeAllForUser(@Param("userId") UUID userId);
}
