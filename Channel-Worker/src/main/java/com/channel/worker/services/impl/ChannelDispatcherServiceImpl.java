package com.channel.worker.services.impl;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.channel.worker.config.WorkerProperties;
import com.channel.worker.idempotency.interfaces.WorkerIdempotencyService;
import com.channel.worker.providers.interfaces.ChannelProvider;
import com.channel.worker.services.interfaces.ChannelDispatcherService;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
public class ChannelDispatcherServiceImpl implements ChannelDispatcherService {

    private static final String SERVICE_NAME = "Channel-Worker";

    private final Map<NotificationType, ChannelProvider> providerByChannel;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final WorkerProperties workerProperties;
    private final WorkerIdempotencyService idempotencyService;

    public ChannelDispatcherServiceImpl(
            final List<ChannelProvider> providers,
            final KafkaTemplate<String, String> kafkaTemplate,
            final ObjectMapper objectMapper,
            final WorkerProperties workerProperties,
            final WorkerIdempotencyService idempotencyService
    ) {
        this.providerByChannel = providers.stream()
                .collect(Collectors.toUnmodifiableMap(ChannelProvider::supportedChannel, Function.identity()));
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.workerProperties = workerProperties;
        this.idempotencyService = idempotencyService;
    }

    @Override
    public void dispatch(final String rawPayload, final NotificationType expectedChannel) {
        NotificationEvent event = objectMapper.readValue(rawPayload, NotificationEvent.class);
        if (event.requestId() != null) {
            MDC.put(X_REQUEST_ID, event.requestId());
        }

        NotificationType channel = event.channel() != null ? event.channel() : expectedChannel;
        boolean claimed = false;
        try {
            claimed = idempotencyService.tryClaim(event.notificationId(), channel);
            if (!claimed) {
                log.info("Duplicate delivery skipped notificationId={} channel={}",
                        event.notificationId(), channel);
                return;
            }

            ChannelProvider provider = providerByChannel.get(channel);
            if (provider == null) {
                throw new ValidationException("No ChannelProvider registered for channel " + channel);
            }

            provider.send(event);
            publishAuditSafely(AuditEvent.of(
                    event.notificationId(),
                    event.requestId(),
                    event.tenantId(),
                    event.userId(),
                    channel,
                    AuditStage.SENT,
                    SERVICE_NAME,
                    "Dispatched via " + provider.getClass().getSimpleName()
            ));
        } catch (RuntimeException ex) {
            // Free the lock on failure so Kafka retries can try again
            if (claimed) {
                idempotencyService.release(event.notificationId(), channel);
            }
            publishAuditSafely(AuditEvent.failure(
                    event.notificationId(),
                    event.requestId(),
                    event.tenantId(),
                    event.userId(),
                    channel,
                    AuditStage.FAILED,
                    SERVICE_NAME,
                    "Channel delivery failed",
                    ex.getMessage()
            ));
            throw ex;
        } finally {
            MDC.remove(X_REQUEST_ID);
        }
    }

    private void publishAuditSafely(final AuditEvent auditEvent) {
        try {
            String key = auditEvent.notificationId() != null ? auditEvent.notificationId() : auditEvent.eventId();
            kafkaTemplate.send(workerProperties.getAuditTopic(), key, objectMapper.writeValueAsString(auditEvent));
        } catch (Exception ex) {
            log.error("Failed to publish audit event stage={} notificationId={}",
                    auditEvent.stage(), auditEvent.notificationId(), ex);
        }
    }
}
