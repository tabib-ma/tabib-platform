package com.teleconsult.doctor.support;

import com.teleconsult.platform.errors.ErrorCode;

/** Codes d'erreur de doctor-service ; miroir de contracts/errors/doctor-errors.json. */
public enum DoctorErrorCode implements ErrorCode {
  NOT_FOUND("DOC_NOT_FOUND", 404),
  PROFILE_NOT_FOUND("DOC_PROFILE_NOT_FOUND", 404),
  SCHEDULE_OVERLAP("DOC_SCHEDULE_OVERLAP", 422),
  SCHEDULE_INVALID("DOC_SCHEDULE_INVALID", 422),
  ABSENCE_INVALID("DOC_ABSENCE_INVALID", 422),
  SLOTS_RANGE_TOO_LONG("DOC_SLOTS_RANGE_TOO_LONG", 400),
  SPECIALTY_UNKNOWN("DOC_SPECIALTY_UNKNOWN", 422),
  SPECIALTY_TAKEN("DOC_SPECIALTY_TAKEN", 409),
  SPECIALTY_IN_USE("DOC_SPECIALTY_IN_USE", 409),
  ILLEGAL_VERIFICATION("DOC_ILLEGAL_VERIFICATION", 409),
  VERSION_CONFLICT("DOC_VERSION_CONFLICT", 409);

  private final String code;
  private final int httpStatus;

  DoctorErrorCode(String code, int httpStatus) {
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
