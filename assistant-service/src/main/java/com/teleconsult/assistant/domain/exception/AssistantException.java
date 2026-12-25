package com.teleconsult.assistant.domain.exception;

import com.teleconsult.platform.errors.DomainException;

/** Exception d'assistant-service. Le message est journalisé : il ne contient jamais la question. */
public final class AssistantException extends DomainException {

  private static final long serialVersionUID = 1L;

  public AssistantException(AssistantErrorCode errorCode, String message) {
    super(errorCode, message);
  }
}
