package com.teleconsult.appointment.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

interface ReadAuditJpaRepository extends JpaRepository<ReadAuditJpaEntity, UUID> {

  /** Transaction dédiée, validée avant le retour : un échec d'écriture sort toujours d'ici. */
  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  <S extends ReadAuditJpaEntity> S save(S entity);
}
