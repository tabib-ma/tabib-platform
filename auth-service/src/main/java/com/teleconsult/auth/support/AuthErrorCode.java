package com.teleconsult.auth.support;

import com.teleconsult.platform.errors.ErrorCode;

/** Codes d'erreur d'auth-service ; miroir de contracts/errors/auth-errors.json. */
public enum AuthErrorCode implements ErrorCode {
  INVALID_CREDENTIALS("AUTH_INVALID_CREDENTIALS", 401),
  ACCOUNT_LOCKED("AUTH_ACCOUNT_LOCKED", 429),
  EMAIL_TAKEN("AUTH_EMAIL_TAKEN", 409),
  WEAK_PASSWORD("AUTH_WEAK_PASSWORD", 422),
  MFA_INVALID_CODE("AUTH_MFA_INVALID_CODE", 401),
  MFA_TOKEN_EXPIRED("AUTH_MFA_TOKEN_EXPIRED", 401),
  MFA_ALREADY_ENABLED("AUTH_MFA_ALREADY_ENABLED", 409),
  REFRESH_INVALID("AUTH_REFRESH_INVALID", 401),
  REFRESH_REUSED("AUTH_REFRESH_REUSED", 401),
  USER_NOT_FOUND("AUTH_USER_NOT_FOUND", 404),
  CANNOT_DISABLE_SELF("AUTH_CANNOT_DISABLE_SELF", 409);

  private final String code;
  private final int httpStatus;

  AuthErrorCode(String code, int httpStatus) {
    this.code = code;
    this.httpStatus = httpStatus;
  }

  @Override
  public String code() {
    return code;
  }

  @Override
  public int httpStatus() {
    return httpStatus;
  }
}
