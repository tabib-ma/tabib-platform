package com.teleconsult.gateway.error;

import com.teleconsult.gateway.filter.CorrelationIdFilter;
import io.netty.channel.ConnectTimeoutException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Erreurs HTTP RFC 9457. Contrats : contracts/http/problem-detail.schema.json,
 * contracts/errors/common-errors.json.
 */
@Component
@Order(-2)
public class GatewayErrorHandler implements ErrorWebExceptionHandler {
  private static final Logger LOG = LoggerFactory.getLogger(GatewayErrorHandler.class);
  private static final JsonMapper JSON = new JsonMapper();

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
    if (exchange.getResponse().isCommitted()) return Mono.error(error);
    Problem mapped = mapError(error);
    if ("COMMON_INTERNAL_ERROR".equals(mapped.code())) LOG.error("Erreur {}", mapped.code(), error);
    return writeProblem(exchange, mapped.status(), mapped.code(), mapped.detail());
  }

  public Mono<Void> writeProblem(
      ServerWebExchange exchange, HttpStatus status, String errorCode, String detail) {
    if (!"COMMON_INTERNAL_ERROR".equals(errorCode)) LOG.warn("Erreur passerelle {}", errorCode);
    var response = exchange.getResponse();
    response.setStatusCode(status);
    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    var body = new LinkedHashMap<String, Object>();
    body.put("type", "about:blank");
    body.put("title", status.getReasonPhrase());
    body.put("status", status.value());
    body.put("detail", detail);
    body.put("code", errorCode);
    body.put("correlationId", exchange.getAttribute(CorrelationIdFilter.ATTRIBUTE_NAME));
    body.put("timestamp", Instant.now().toString());
    var buffer = response.bufferFactory().wrap(JSON.writeValueAsBytes(body));
    return response.writeWith(Mono.just(buffer));
  }

  private static Problem mapError(Throwable error) {
    int status = error instanceof NotFoundException ? 503 : 500;
    for (var cause = error; cause != null && status == 500; cause = cause.getCause()) {
      if (cause instanceof ConnectException
          || cause instanceof UnknownHostException
          || cause instanceof ConnectTimeoutException) status = 503;
      else if (cause instanceof TimeoutException
          || cause instanceof io.netty.handler.timeout.TimeoutException) status = 504;
    }
    if (status == 500 && error instanceof ResponseStatusException r)
      status = r.getStatusCode().value();
    return switch (status) {
      case 401 -> new Problem(HttpStatus.UNAUTHORIZED, "COMMON_UNAUTHORIZED", "Non authentifié.");
      case 403 -> new Problem(HttpStatus.FORBIDDEN, "COMMON_FORBIDDEN", "Accès refusé.");
      case 404 -> new Problem(HttpStatus.NOT_FOUND, "COMMON_ROUTE_NOT_FOUND", "Route introuvable.");
      case 503 ->
          new Problem(
              HttpStatus.SERVICE_UNAVAILABLE,
              "COMMON_SERVICE_UNAVAILABLE",
              "Service indisponible.");
      case 504 -> new Problem(HttpStatus.GATEWAY_TIMEOUT, "COMMON_TIMEOUT", "Délai dépassé.");
      default ->
          new Problem(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_INTERNAL_ERROR", "Erreur interne.");
    };
  }

  private record Problem(HttpStatus status, String code, String detail) {}
}
