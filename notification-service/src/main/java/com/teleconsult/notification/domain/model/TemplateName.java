package com.teleconsult.notification.domain.model;

/** Modèles d'email ; {@link #toString()} donne le nom du contrat event-mapping.json. */
public enum TemplateName {
  WELCOME("welcome"),
  APPOINTMENT_REQUESTED("appointment-requested"),
  APPOINTMENT_CONFIRMED("appointment-confirmed"),
  APPOINTMENT_REJECTED("appointment-rejected"),
  APPOINTMENT_CANCELLED("appointment-cancelled"),
  APPOINTMENT_REMINDER("appointment-reminder");

  private final String id;

  TemplateName(String id) {
    this.id = id;
  }

  @Override
  public String toString() {
    return id;
  }
}
