package com.teleconsult.notification.domain.exception;

import com.teleconsult.platform.errors.ErrorCode;

/** Codes internes : le service n'a pas d'API publique, donc pas de catalogue dans contracts/. */
public enum NotificationErrorCode implements ErrorCode {
  RECIPIENT_NOT_FOUND("NOTIF_RECIPIENT_NOT_FOUND", 404),
  ILLEGAL_TRANSITION("NOTIF_ILLEGAL_TRANSITION", 409),
  EMAIL_UNAVAILABLE("NOTIF_EMAIL_UNAVAILABLE", 503),
  EMAIL_REJECTED("NOTIF_EMAIL_REJECTED", 502);

  private final String code;
  private final int httpStatus;

  NotificationErrorCode(String code, int httpStatus) {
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
