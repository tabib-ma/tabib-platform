package com.teleconsult.platform.errors;

/** Exception levée par le domaine (règle métier, conflit, absence). */
public abstract class DomainException extends PlatformException {

  protected DomainException(ErrorCode errorCode, String message) {
    super(errorCode, message);
  }
}
