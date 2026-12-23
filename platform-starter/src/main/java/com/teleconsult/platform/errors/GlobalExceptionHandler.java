package com.teleconsult.platform.errors;

import com.teleconsult.platform.correlation.CorrelationIdFilter;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Seul gestionnaire d'erreurs HTTP (RFC 9457), journalise une seule fois sans détail sensible.
 * Contrats : contracts/http/problem-detail.schema.json, contracts/errors/common-errors.json.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private static final String VALIDATION_FAILED = "COMMON_VALIDATION_FAILED";
  private static final String ROUTE_NOT_FOUND = "COMMON_ROUTE_NOT_FOUND";
  private static final String INTERNAL_ERROR = "COMMON_INTERNAL_ERROR";

  @ExceptionHandler(PlatformException.class)
  public ProblemDetail handle(PlatformException ex) {
    ErrorCode code = ex.errorCode();
    if (code.httpStatus() >= 500) {
      LOG.error("Erreur {}", code.code(), ex);
      return problem(
          HttpStatus.valueOf(code.httpStatus()), code.code(), "Une erreur technique est survenue.");
    }
    LOG.warn("Erreur {} : {}", code.code(), ex.getMessage());
    return problem(HttpStatus.valueOf(code.httpStatus()), code.code(), ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
    List<ValidationError> errors = new ArrayList<>();
    ex.getBindingResult()
        .getFieldErrors()
        .forEach(
            e -> errors.add(new ValidationError(e.getField(), safeMsg(e.getDefaultMessage()))));
    ex.getBindingResult()
        .getGlobalErrors()
        .forEach(e ->
            errors.add(new ValidationError(e.getObjectName(), safeMsg(e.getDefaultMessage()))));
    LOG.warn("Erreur {} ({} champ(s) invalide(s))", VALIDATION_FAILED, errors.size());
    ProblemDetail pd =
        problem(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Données de requête invalides.");
    pd.setProperty("errors", errors);
    return pd;
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ProblemDetail handleMethodValidation(HandlerMethodValidationException ex) {
    List<ValidationError> errors = new ArrayList<>();
    ex.getParameterValidationResults()
        .forEach(r -> {
          String field = r.getMethodParameter().getParameterName();
          r.getResolvableErrors()
              .forEach(e ->
                  errors.add(
                      new ValidationError(
                          field != null ? field : "param", safeMsg(e.getDefaultMessage()))));
        });
    LOG.warn("Erreur {} ({} paramètre(s) invalide(s))", VALIDATION_FAILED, errors.size());
    ProblemDetail pd =
        problem(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Paramètres de requête invalides.");
    pd.setProperty("errors", errors);
    return pd;
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadable(HttpMessageNotReadableException ex) {
    LOG.warn("Erreur {} : corps de requête illisible", VALIDATION_FAILED);
    return problem(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Corps de requête invalide.");
  }

  @ExceptionHandler({
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class,
    ServletRequestBindingException.class
  })
  public ProblemDetail handleParamError(Exception ex) {
    String field =
        ex instanceof MethodArgumentTypeMismatchException m
            ? m.getName()
            : ex instanceof MissingServletRequestParameterException p ? p.getParameterName() : null;
    String safe = field != null ? field : "param";
    LOG.warn("Erreur {} : paramètre {}", VALIDATION_FAILED, safe);
    ProblemDetail pd = problem(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Paramètre invalide.");
    pd.setProperty("errors", List.of(new ValidationError(safe, "Paramètre invalide.")));
    return pd;
  }

  @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
  public ProblemDetail handleNotFound(Exception ex) {
    LOG.warn("Erreur {} : route introuvable", ROUTE_NOT_FOUND);
    return problem(HttpStatus.NOT_FOUND, ROUTE_NOT_FOUND, "Route introuvable.");
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex) throws Exception {
    for (Class<?> t = ex.getClass(); t != null; t = t.getSuperclass()) {
      String n = t.getName();
      if ("org.springframework.security.access.AccessDeniedException".equals(n)
          || "org.springframework.security.core.AuthenticationException".equals(n)) {
        throw ex;
      }
    }
    LOG.error("Erreur inattendue", ex);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR, "Une erreur interne est survenue.");
  }

  private static String safeMsg(String message) {
    return message != null && !message.isBlank() ? message : "Valeur invalide";
  }

  private static ProblemDetail problem(HttpStatus status, String code, String detail) {
    ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
    pd.setType(URI.create("about:blank"));
    pd.setProperty("code", code);
    pd.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
    pd.setProperty("timestamp", Instant.now().toString());
    return pd;
  }

  public record ValidationError(String field, String message) {}
}
