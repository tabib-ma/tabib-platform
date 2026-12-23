package com.teleconsult.doctor.support;

import com.teleconsult.platform.errors.DomainException;

/** Exception metier de doctor-service. Un code par cas, message sans donnee de sante. */
public final class DoctorException extends DomainException {

  private static final long serialVersionUID = 1L;

  public DoctorException(DoctorErrorCode errorCode, String message) {
    super(errorCode, message);
  }

  @Override
  public DoctorErrorCode errorCode() {
    return (DoctorErrorCode) super.errorCode();
  }
}
