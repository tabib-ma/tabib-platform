package com.teleconsult.appointment.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ReadAuditJpaRepository extends JpaRepository<ReadAuditJpaEntity, UUID> {}
