package com.teleconsult.appointment.domain.exception;

import com.teleconsult.platform.errors.DomainException;

/**
 * Exception métier d'appointment-service. Une seule classe, un code par cas : le front lit le code,
 * le message reste lisible et ne contient jamais de donnée de santé.
 */
public final class AppointmentException extends DomainException {

  private static final long serialVersionUID = 1L;

  public AppointmentException(AppointmentErrorCode errorCode, String message) {
    super(errorCode, message);
  }

  @Override
  public AppointmentErrorCode errorCode() {
    return (AppointmentErrorCode) super.errorCode();
  }
}
