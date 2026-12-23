package com.notification.processor.pubsub.publisher;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Service;

import com.notification.common.models.AuditEvent;
import com.notification.common.models.IngestTopicDTO;
import com.notification.common.models.NotificationEvent;
import com.notification.processor.config.ApplicationProperties;
import com.notification.processor.pubsub.fallback.GenericFallbackPublisher;
import com.notification.processor.pubsub.primary.GenericProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class GenericPublisherImpl implements GenericPublisher {

    private final ObjectMapper objectMapper;
    private final ApplicationProperties properties;
    private final List<GenericProvider> genericProviders;
    private final List<GenericFallbackPublisher> fallbackPublishers;

    @Override
    public void sendData(final String topic, final Object object) {
        sendNotification(topic, resolvePartitionKey(object), objectMapper.writeValueAsString(object));
    }

    @Override
    public void sendDataToIngest(final Object object) {
        sendData(properties.getIngestTopic(), object);
    }

    @Override
    public void sendDataToAudit(final Object object) {
        sendData(properties.getAuditTopic(), object);
    }

    @Override
    public void sendNotification(final String topic, final String message) {
        sendNotification(topic, null, message);
    }

    private void sendNotification(final String topic, final String key, final String message) {
        log.info("Sending notification using generic publisher");

        AtomicBoolean success = new AtomicBoolean(false);

        genericProviders.forEach(provider -> {
            boolean publisherStatus = provider.sendNotification(topic, key, message);
            if (!success.get()) {
                success.set(publisherStatus);
            }

            if (publisherStatus) {
                log.info("Notification sent to topic={} using provider={}", topic, provider.getClass().getSimpleName());
            } else {
                log.error("Error while publishing data for topic={} using provider={}", topic, provider.getClass().getSimpleName());
            }
        });

        fallbackPublishers.forEach(fallback -> {
            if (!success.get()) {
                boolean publisherStatus = fallback.sendNotification(topic, message);
                if (publisherStatus) {
                    success.set(true);
                    log.info("Notification sent to topic={} using fallback provider={}", topic, fallback.getClass().getSimpleName());
                } else {
                    log.error("Error while publishing data for topic={} using fallback provider={}", topic, fallback.getClass().getSimpleName());
                }
            }
        });

        if (!success.get()) {
            throw new IllegalStateException("Failed to publish message to topic: " + topic);
        }
    }

    private String resolvePartitionKey(final Object object) {
        if (object instanceof NotificationEvent event) {
            return event.notificationId();
        }
        if (object instanceof AuditEvent audit) {
            return audit.notificationId() != null ? audit.notificationId() : audit.eventId();
        }
        if (object instanceof IngestTopicDTO dto) {
            return dto.getUserId();
        }
        return null;
    }
}
