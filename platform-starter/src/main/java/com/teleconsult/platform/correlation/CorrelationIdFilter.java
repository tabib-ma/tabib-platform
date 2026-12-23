package com.teleconsult.platform.correlation;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/** Propage ou génère X-Correlation-Id dans la réponse et le MDC. Contrat : contracts/README.md. */
public class CorrelationIdFilter extends OncePerRequestFilter implements Ordered {

  public static final String HEADER_NAME = "X-Correlation-Id";
  public static final String MDC_KEY = "correlationId";
  private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9._:/-]{1,128}$");

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String raw = request.getHeader(HEADER_NAME);
    String candidate = raw == null ? null : raw.trim();
    String id =
        candidate != null && SAFE_ID.matcher(candidate).matches()
            ? candidate
            : UUID.randomUUID().toString();
    MDC.put(MDC_KEY, id);
    response.setHeader(HEADER_NAME, id);
    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }
}
