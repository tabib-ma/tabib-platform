package com.teleconsult.appointment.domain.exception;

import com.teleconsult.platform.errors.DomainException;
import com.teleconsult.platform.errors.ErrorCode;

/** Même Idempotency-Key avec un autre corps. Contrat : contracts/errors/common-errors.json. */
public class IdempotencyKeyReusedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public IdempotencyKeyReusedException() {
    super(
        new KeyReused("COMMON_IDEMPOTENCY_KEY_REUSED", 422),
        "Cette clé a déjà servi pour une autre demande.");
  }

  private record KeyReused(String code, int httpStatus) implements ErrorCode {}
}
