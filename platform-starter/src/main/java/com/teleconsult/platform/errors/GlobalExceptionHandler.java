package com.teleconsult.platform.errors;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Seul gestionnaire d'erreurs HTTP : toute exception devient un ProblemDetail (RFC 9457) avec code,
 * correlationId et horodatage. Journalise une seule fois, sans détail sensible.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(PlatformException.class)
  public ProblemDetail handle(PlatformException ex) {
    ErrorCode code = ex.errorCode();
    if (code.httpStatus() >= 500) {
      LOG.error("Erreur {}", code.code(), ex);
    } else {
      LOG.warn("Erreur {} : {}", code.code(), ex.getMessage());
    }
    return problem(HttpStatus.valueOf(code.httpStatus()), code.code(), ex.getMessage());
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex) {
    LOG.error("Erreur inattendue", ex);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_INTERNAL_ERROR", "Une erreur est survenue.");
  }

  private static ProblemDetail problem(HttpStatus status, String code, String detail) {
    ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
    pd.setProperty("code", code);
    pd.setProperty("correlationId", MDC.get("correlationId"));
    pd.setProperty("timestamp", Instant.now().toString());
    return pd;
  }
}
