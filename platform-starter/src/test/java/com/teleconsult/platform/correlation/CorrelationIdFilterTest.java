package com.teleconsult.platform.correlation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

  private final CorrelationIdFilter filter = new CorrelationIdFilter();

  @Test
  void reprendEnteteValideEtGenereSinon() throws Exception {
    for (String in : new String[] {"corr-1234.abc", null, "  ", "bad\r\nheader"}) {
      MockHttpServletRequest req = new MockHttpServletRequest();
      if (in != null) req.addHeader(CorrelationIdFilter.HEADER_NAME, in);
      MockHttpServletResponse res = new MockHttpServletResponse();
      AtomicReference<String> seen = new AtomicReference<>();
      filter.doFilter(req, res, (r, s) -> seen.set(MDC.get(CorrelationIdFilter.MDC_KEY)));
      String out = res.getHeader(CorrelationIdFilter.HEADER_NAME);
      assertThat(out).isEqualTo(seen.get());
      assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
      if ("corr-1234.abc".equals(in)) assertThat(out).isEqualTo(in);
      else assertThat(UUID.fromString(out)).isNotNull();
    }
  }

  @Test
  void nettoieLeMdcSurException() {
    var req = new MockHttpServletRequest();
    var res = new MockHttpServletResponse();
    assertThatThrownBy(() ->
            filter.doFilter(
                req,
                res,
                (r, s) -> {
                  throw new IllegalStateException("x");
                }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }
}
