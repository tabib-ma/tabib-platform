package com.teleconsult.platform.errors;

/** Exception levée par un adaptateur (dépendance indisponible, délai dépassé). */
public abstract class TechnicalException extends PlatformException {

  protected TechnicalException(ErrorCode errorCode, String message) {
    super(errorCode, message);
  }
}
