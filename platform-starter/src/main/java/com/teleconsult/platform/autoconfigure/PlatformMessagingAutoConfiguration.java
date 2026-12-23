package com.teleconsult.platform.autoconfigure;

import com.teleconsult.platform.consumer.DeadLetterRouter;
import com.teleconsult.platform.consumer.JdbcProcessedEventRepository;
import com.teleconsult.platform.consumer.ProcessedEventRepository;
import com.teleconsult.platform.errors.DomainException;
import com.teleconsult.platform.events.EventEnvelopeFactory;
import com.teleconsult.platform.outbox.KafkaOutboxRelay;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import com.teleconsult.platform.outbox.OutboxRepository;
import java.time.Clock;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Active l'outbox et la consommation idempotente dans un service qui a une base et Kafka. */
@AutoConfiguration(
    after = {
      JdbcClientAutoConfiguration.class,
      KafkaAutoConfiguration.class,
      JacksonAutoConfiguration.class
    })
@ConditionalOnClass({JdbcClient.class, KafkaTemplate.class, JsonMapper.class})
@ConditionalOnBean({JdbcClient.class, KafkaTemplate.class, JsonMapper.class})
@EnableScheduling
public class PlatformMessagingAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  EventEnvelopeFactory eventEnvelopeFactory(@Value("${spring.application.name}") String producer) {
    return new EventEnvelopeFactory(producer, Clock.systemUTC());
  }

  @Bean
  @ConditionalOnMissingBean
  OutboxRepository outboxRepository(JdbcClient jdbc) {
    return new OutboxRepository(jdbc);
  }

  @Bean
  @ConditionalOnMissingBean
  OutboxEventPublisher outboxEventPublisher(
      EventEnvelopeFactory envelopes, OutboxRepository outbox, JsonMapper json) {
    return new OutboxEventPublisher(envelopes, outbox, json);
  }

  @Bean
  @ConditionalOnMissingBean
  KafkaOutboxRelay kafkaOutboxRelay(
      OutboxRepository outbox,
      KafkaTemplate<String, String> kafka,
      PlatformTransactionManager transactions) {
    return new KafkaOutboxRelay(
        outbox, kafka, new TransactionTemplate(transactions), Clock.systemUTC());
  }

  @Bean
  @ConditionalOnMissingBean
  ProcessedEventRepository processedEventRepository(JdbcClient jdbc) {
    return new JdbcProcessedEventRepository(jdbc);
  }

  /** Le contrat AsyncAPI ne prévoit pas de DLQ pour doctor-schedules, rejouable depuis le début. */
  @Bean
  @ConditionalOnMissingBean
  DeadLetterRouter deadLetterRouter(
      KafkaTemplate<String, String> kafka,
      @Value("${platform.consumer.topics-without-dlq:doctor-schedules}") Set<String> withoutDlq) {
    return new DeadLetterRouter(kafka, withoutDlq);
  }

  /** Erreur de format ou de règle : DLQ tout de suite. Autre erreur : réessais, puis DLQ. */
  @Bean
  @ConditionalOnMissingBean(CommonErrorHandler.class)
  DefaultErrorHandler kafkaErrorHandler(
      DeadLetterRouter router,
      @Value("${platform.consumer.retry-delay-ms:1000}") long delay,
      @Value("${platform.consumer.max-retries:3}") long maxRetries) {
    DefaultErrorHandler handler =
        new DefaultErrorHandler(router::route, new FixedBackOff(delay, maxRetries));
    handler.addNotRetryableExceptions(
        JacksonException.class, IllegalArgumentException.class, DomainException.class);
    return handler;
  }
}
