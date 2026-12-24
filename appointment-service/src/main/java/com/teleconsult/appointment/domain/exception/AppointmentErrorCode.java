package com.teleconsult.appointment.domain.exception;

import com.teleconsult.platform.errors.ErrorCode;

/** Codes d'erreur d'appointment-service ; miroir de contracts/errors/appointment-errors.json. */
public enum AppointmentErrorCode implements ErrorCode {
  SLOT_TAKEN("APPT_SLOT_TAKEN", 409),
  SLOT_IN_PAST("APPT_SLOT_IN_PAST", 422),
  DOCTOR_UNAVAILABLE("APPT_DOCTOR_UNAVAILABLE", 422),
  PATIENT_OVERLAP("APPT_PATIENT_OVERLAP", 409),
  NOT_FOUND("APPT_NOT_FOUND", 404),
  FORBIDDEN("APPT_FORBIDDEN", 403),
  ILLEGAL_TRANSITION("APPT_ILLEGAL_TRANSITION", 409),
  CANCELLATION_TOO_LATE("APPT_CANCELLATION_TOO_LATE", 409),
  REJECTION_REASON_REQUIRED("APPT_REJECTION_REASON_REQUIRED", 422),
  OUTSIDE_CONSULTATION_WINDOW("APPT_OUTSIDE_CONSULTATION_WINDOW", 409),
  IDEMPOTENCY_REPLAY("APPT_IDEMPOTENCY_REPLAY", 409);

  private final String code;
  private final int httpStatus;

  AppointmentErrorCode(String code, int httpStatus) {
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
