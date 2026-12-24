package com.teleconsult.platform.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.platform.correlation.CorrelationIdFilter;
import com.teleconsult.platform.errors.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

class PlatformAutoConfigurationTest {

  private final AutoConfigurations config = AutoConfigurations.of(PlatformAutoConfiguration.class);

  @Test
  void activeLesBeansWebEtRespecteLaSurcharge() {
    new WebApplicationContextRunner()
        .withConfiguration(config)
        .run(ctx -> {
          assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class);
          assertThat(ctx).hasSingleBean(CorrelationIdFilter.class);
        });
    new WebApplicationContextRunner()
        .withConfiguration(config)
        .withBean(GlobalExceptionHandler.class, GlobalExceptionHandler::new)
        .withBean(CorrelationIdFilter.class, CorrelationIdFilter::new)
        .run(ctx -> {
          assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class);
          assertThat(ctx).hasSingleBean(CorrelationIdFilter.class);
        });
    new ApplicationContextRunner()
        .withConfiguration(config)
        .run(ctx -> {
          assertThat(ctx).doesNotHaveBean(GlobalExceptionHandler.class);
          assertThat(ctx).doesNotHaveBean(CorrelationIdFilter.class);
        });
  }
}
