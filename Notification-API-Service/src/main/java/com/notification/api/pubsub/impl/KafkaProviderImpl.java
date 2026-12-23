package com.notification.api.pubsub.impl;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.notification.api.pubsub.interfaces.KafkaProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(value = "messaging.providers.kafka.enabled", havingValue = "true")
public class KafkaProviderImpl implements KafkaProvider {

    private static final long SEND_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafkaTemplate;

    @Override
    public boolean sendNotification(final String topic, final String message) {
        return sendNotification(topic, null, message);
    }

    @Override
    public boolean sendNotification(final String topic, final String key, final String message) {
        try {
            // Wait for broker ack so caller can roll back Idempotency-Key if publishing fails
            kafkaTemplate.send(topic, key, message).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.info("Kafka data published to topic={} key={}", topic, key);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Interrupted while publishing to Kafka topic={}", topic, e);
            return false;
        } catch (Exception e) {
            log.error("Error while publishing data to Kafka topic={}", topic, e);
            return false;
        }
    }
}
