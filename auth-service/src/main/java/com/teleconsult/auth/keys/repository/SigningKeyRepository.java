package com.teleconsult.auth.keys.repository;

import com.teleconsult.auth.keys.model.SigningKey;
import com.teleconsult.auth.keys.model.SigningKeyStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acces aux cles de signature. */
public interface SigningKeyRepository extends JpaRepository<SigningKey, String> {

  Optional<SigningKey> findFirstByStatus(SigningKeyStatus status);

  List<SigningKey> findByStatusIn(List<SigningKeyStatus> statuses);
}
