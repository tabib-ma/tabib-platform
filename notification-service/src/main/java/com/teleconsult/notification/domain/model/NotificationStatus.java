package com.teleconsult.notification.domain.model;

/** Cycle de vie : PENDING, puis SENT ou FAILED. */
public enum NotificationStatus {
  PENDING,
  SENT,
  FAILED
}
