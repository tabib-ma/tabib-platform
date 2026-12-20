package com.teleconsult.platform.errors;

/** Racine de toutes les exceptions de la plateforme (doc, section exceptions). */
public abstract class PlatformException extends RuntimeException {

  private final transient ErrorCode errorCode;

  protected PlatformException(ErrorCode errorCode, String message) {
    super(message);
    this.errorCode = errorCode;
  }

  public ErrorCode errorCode() {
    return errorCode;
  }
}
