package com.teleconsult.notification.domain.exception;

import com.teleconsult.platform.errors.DomainException;

/** Exception de notification-service ; le message ne contient ni email ni donnée de santé. */
public final class NotificationException extends DomainException {

  private static final long serialVersionUID = 1L;

  public NotificationException(NotificationErrorCode errorCode, String message) {
    super(errorCode, message);
  }
}
