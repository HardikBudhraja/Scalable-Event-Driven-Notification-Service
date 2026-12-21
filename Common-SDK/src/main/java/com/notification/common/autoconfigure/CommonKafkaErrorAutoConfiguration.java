package com.notification.common.autoconfigure;

import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DeserializationException;

import com.notification.common.exception.ResourceNotFoundException;
import com.notification.common.exception.ValidationException;
import com.notification.common.kafka.DeadLetterHandlerSupport;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@AutoConfiguration(afterName = {
        "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
        "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration",
        "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
        "org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration"
})
@ConditionalOnClass({KafkaTemplate.class, DefaultErrorHandler.class})
@ConditionalOnProperty(name = "spring.kafka.bootstrap-servers")
public class CommonKafkaErrorAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(CommonErrorHandler.class)
    public CommonErrorHandler commonKafkaErrorHandler(
            final KafkaOperations<Object, Object> kafkaOperations,
            @Value("${notification.kafka.retry.initial-interval-ms:1000}") final long initialIntervalMs,
            @Value("${notification.kafka.retry.multiplier:2.0}") final double multiplier,
            @Value("${notification.kafka.retry.max-retries:3}") final int maxRetries
    ) {
        // Use partition -1 so Kafka picks any available partition if the .dlq topic has fewer partitions
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaOperations,
                (record, ex) -> new TopicPartition(record.topic() + ".dlq", -1)
        );

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(maxRetries);
        backOff.setInitialInterval(initialIntervalMs);
        backOff.setMultiplier(multiplier);
        backOff.setMaxInterval(Math.max(initialIntervalMs * 10, 10_000L));

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(
                ValidationException.class,
                ResourceNotFoundException.class,
                IllegalArgumentException.class,
                DeserializationException.class,
                JacksonException.class
        );
        errorHandler.setRetryListeners((record, ex, deliveryAttempt) -> log.warn(
                "Kafka retry attempt={} topic={} offset={} reason={}",
                deliveryAttempt, record.topic(), record.offset(), ex.getMessage()
        ));
        return errorHandler;
    }

    @Bean
    @ConditionalOnMissingBean
    public DeadLetterHandlerSupport deadLetterHandlerSupport(
            final KafkaTemplate<String, String> kafkaTemplate,
            final ObjectMapper objectMapper,
            @Value("${kafka.audit.topic:notification-audit}") final String auditTopic,
            @Value("${SLACK_WEBHOOK_URL:}") final String slackWebhookUrl
    ) {
        return new DeadLetterHandlerSupport(kafkaTemplate, objectMapper, auditTopic, slackWebhookUrl);
    }
}
