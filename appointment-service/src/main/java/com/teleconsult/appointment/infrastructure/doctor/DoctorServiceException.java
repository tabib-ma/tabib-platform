package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.platform.errors.ErrorCode;
import com.teleconsult.platform.errors.TechnicalException;

/** doctor-service injoignable ou en erreur : 503, le patient peut réessayer. */
class DoctorServiceException extends TechnicalException {

  private static final long serialVersionUID = 1L;

  DoctorServiceException(Throwable cause) {
    this("doctor-service en échec : " + cause.getClass().getSimpleName());
    initCause(cause);
  }

  /** Sans appel, donc sans cause. */
  DoctorServiceException(String message) {
    super(new Unavailable("COMMON_SERVICE_UNAVAILABLE", 503), message);
  }

  private record Unavailable(String code, int httpStatus) implements ErrorCode {}
}
