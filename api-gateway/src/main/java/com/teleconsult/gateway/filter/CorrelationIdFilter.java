package com.teleconsult.gateway.filter;

import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Propage ou génère X-Correlation-Id. Contrat : contracts/README.md. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter implements WebFilter {
  public static final String HEADER_NAME = "X-Correlation-Id";
  public static final String ATTRIBUTE_NAME = "correlationId";
  private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9._:/-]{1,128}$");

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String rawHeader = exchange.getRequest().getHeaders().getFirst(HEADER_NAME);
    String candidate = rawHeader == null ? null : rawHeader.trim();
    boolean valid = candidate != null && SAFE_ID.matcher(candidate).matches();
    String correlationId = valid ? candidate : UUID.randomUUID().toString();
    exchange.getAttributes().put(ATTRIBUTE_NAME, correlationId);
    var request =
        exchange.getRequest().mutate().headers(h -> h.set(HEADER_NAME, correlationId)).build();
    var mutated = exchange.mutate().request(request).build();
    mutated
        .getResponse()
        .beforeCommit(() -> {
          mutated.getResponse().getHeaders().set(HEADER_NAME, correlationId);
          return Mono.empty();
        });
    return chain.filter(mutated);
  }
}
