package com.teleconsult.appointment.infrastructure.doctor;

import com.teleconsult.platform.errors.ErrorCode;
import com.teleconsult.platform.errors.TechnicalException;

/** doctor-service injoignable ou en erreur : 503, le patient peut réessayer. */
class DoctorServiceException extends TechnicalException {

  private static final long serialVersionUID = 1L;

  DoctorServiceException(Throwable cause) {
    super(new Unavailable("COMMON_SERVICE_UNAVAILABLE", 503), "doctor-service indisponible");
    initCause(cause);
  }

  private record Unavailable(String code, int httpStatus) implements ErrorCode {}
}
