package com.teleconsult.assistant.domain.exception;

import com.teleconsult.platform.errors.ErrorCode;

/** Codes d'erreur d'assistant-service ; miroir de contracts/errors/assistant-errors.json. */
public enum AssistantErrorCode implements ErrorCode {
  QUESTION_INVALID("ASSIST_QUESTION_INVALID", 422),
  UNAVAILABLE("ASSIST_UNAVAILABLE", 503);

  private final String code;
  private final int httpStatus;

  AssistantErrorCode(String code, int httpStatus) {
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
