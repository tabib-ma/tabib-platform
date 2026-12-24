package com.teleconsult.notification.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RecipientJpaRepository extends JpaRepository<RecipientJpaEntity, UUID> {}
