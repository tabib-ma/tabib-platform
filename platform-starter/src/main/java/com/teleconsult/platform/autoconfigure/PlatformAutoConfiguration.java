package com.teleconsult.platform.autoconfigure;

import com.teleconsult.platform.correlation.CorrelationIdFilter;
import com.teleconsult.platform.errors.GlobalExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;

/** Active les briques du starter dans chaque service. */
@AutoConfiguration
public class PlatformAutoConfiguration {

  @Bean
  @ConditionalOnWebApplication(type = Type.SERVLET)
  @ConditionalOnMissingBean
  GlobalExceptionHandler globalExceptionHandler() {
    return new GlobalExceptionHandler();
  }

  @Bean
  @ConditionalOnWebApplication(type = Type.SERVLET)
  @ConditionalOnMissingBean
  CorrelationIdFilter correlationIdFilter() {
    return new CorrelationIdFilter();
  }
}
