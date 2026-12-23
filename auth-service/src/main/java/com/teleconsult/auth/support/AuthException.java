package com.teleconsult.auth.support;

import com.teleconsult.platform.errors.DomainException;

/**
 * Exception metier d'auth-service. Un code par cas ; le message reste lisible et ne contient jamais
 * de secret ni de donnee personnelle.
 */
public final class AuthException extends DomainException {

  private static final long serialVersionUID = 1L;

  public AuthException(AuthErrorCode errorCode, String message) {
    super(errorCode, message);
  }

  @Override
  public AuthErrorCode errorCode() {
    return (AuthErrorCode) super.errorCode();
  }
}
