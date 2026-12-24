package com.teleconsult.gateway.filter;

import java.util.Locale;
import java.util.Set;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Retire les en-têtes internes envoyés par le client. Contrat : contracts/README.md. */
@Component
public class StripSensitiveHeadersFilter implements GlobalFilter, Ordered {
  private static final Set<String> FORBIDDEN_HEADERS =
      Set.of(
          "x-user-id",
          "x-user-roles",
          "x-user-role",
          "x-user-mfa",
          "x-authenticated-user",
          "x-forwarded-user",
          "x-forwarded-roles");

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 20;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    var request =
        exchange
            .getRequest()
            .mutate()
            .headers(headers ->
                headers.headerNames().stream()
                    .filter(StripSensitiveHeadersFilter::isSensitive)
                    .toList()
                    .forEach(headers::remove))
            .build();
    return chain.filter(exchange.mutate().request(request).build());
  }

  private static boolean isSensitive(String headerName) {
    String normalized = headerName.toLowerCase(Locale.ROOT);
    return FORBIDDEN_HEADERS.contains(normalized) || normalized.startsWith("x-internal-");
  }
}
