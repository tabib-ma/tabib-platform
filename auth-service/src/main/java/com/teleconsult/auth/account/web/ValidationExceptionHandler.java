package com.teleconsult.auth.account.web;

import java.time.Instant;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Transforme les echecs de validation du corps en ProblemDetail 400 (et non 500). */
@RestControllerAdvice
public class ValidationExceptionHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handle(MethodArgumentNotValidException ex) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Requete invalide.");
    problem.setProperty("code", "COMMON_VALIDATION");
    problem.setProperty("correlationId", MDC.get("correlationId"));
    problem.setProperty("timestamp", Instant.now().toString());
    return problem;
  }
}
