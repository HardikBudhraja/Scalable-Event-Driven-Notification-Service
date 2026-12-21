package com.notification.common.kafka;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;

import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;
import com.notification.common.utils.CommonUtils;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class DeadLetterHandlerSupport {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String auditTopic;
    private final String slackWebhookUrl;

    public DeadLetterHandlerSupport(
            final KafkaTemplate<String, String> kafkaTemplate,
            final ObjectMapper objectMapper,
            final String auditTopic,
            final String slackWebhookUrl
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.auditTopic = auditTopic;
        this.slackWebhookUrl = slackWebhookUrl;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    public void handleDeadLetter(
            final String serviceName,
            final String dlqTopic,
            final String rawPayload,
            final String exceptionMessage
    ) {
        ParsedDlqMeta meta = parseMetadata(rawPayload);
        if (CommonUtils.isNotEmpty(meta.requestId())) {
            MDC.put(X_REQUEST_ID, meta.requestId());
        }

        try {
            String errorDetail = CommonUtils.isNotEmpty(exceptionMessage)
                    ? exceptionMessage
                    : "Message exhausted retries and moved to " + dlqTopic;

            log.error("DLT received message service={} dlqTopic={} notificationId={} requestId={} error={}",
                    serviceName, dlqTopic, meta.notificationId(), meta.requestId(), errorDetail);

            AuditEvent deadLetterAudit = AuditEvent.failure(
                    meta.notificationId(),
                    meta.requestId(),
                    meta.tenantId(),
                    meta.userId(),
                    meta.channel(),
                    AuditStage.DEAD_LETTERED,
                    serviceName,
                    "Routed to dead-letter topic " + dlqTopic,
                    errorDetail
            );

            String key = meta.notificationId() != null ? meta.notificationId() : deadLetterAudit.eventId();
            kafkaTemplate.send(auditTopic, key, objectMapper.writeValueAsString(deadLetterAudit));

            sendSlackAlertIfConfigured(serviceName, dlqTopic, meta, errorDetail);
        } finally {
            MDC.remove(X_REQUEST_ID);
        }
    }

    private ParsedDlqMeta parseMetadata(final String rawPayload) {
        if (CommonUtils.isEmpty(rawPayload)) {
            return new ParsedDlqMeta(null, null, null, null, null);
        }
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String requestId = textOrNull(root, "requestId");
            String notificationId = textOrNull(root, "notificationId");
            if (notificationId == null) {
                notificationId = requestId;
            }
            String userId = textOrNull(root, "userId");

            UUID tenantId = null;
            String rawTenant = textOrNull(root, "tenantId");
            if (rawTenant != null) {
                try {
                    tenantId = UUID.fromString(rawTenant);
                } catch (IllegalArgumentException ignored) {
                    tenantId = null;
                }
            }

            NotificationType channel = parseChannel(textOrNull(root, "channel"));
            if (channel == null) {
                channel = parseChannel(textOrNull(root, "notificationType"));
            }

            return new ParsedDlqMeta(notificationId, requestId, tenantId, userId, channel);
        } catch (Exception ex) {
            // Malformed or non-JSON messages still need to be logged and audited
            return new ParsedDlqMeta(null, null, null, null, null);
        }
    }

    private NotificationType parseChannel(final String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return NotificationType.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String textOrNull(final JsonNode root, final String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        String text = node.stringValue(null);
        return (text != null && !text.isBlank()) ? text : null;
    }

    private void sendSlackAlertIfConfigured(
            final String serviceName,
            final String dlqTopic,
            final ParsedDlqMeta meta,
            final String errorDetail
    ) {
        if (CommonUtils.isEmpty(slackWebhookUrl)) {
            return;
        }
        try {
            String summary = String.format(
                    "[DLQ ALERT] service=%s topic=%s notificationId=%s requestId=%s error=%s",
                    serviceName, dlqTopic, meta.notificationId(), meta.requestId(), errorDetail
            );
            String payload = objectMapper.writeValueAsString(Map.of("text", summary));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(slackWebhookUrl))
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                log.warn("Slack DLT webhook returned status={}", response.statusCode());
            }
        } catch (Exception ex) {
            // Do not break DLQ handling if Slack is down or slow
            log.warn("Failed to post DLT alert to Slack webhook", ex);
        }
    }

    private record ParsedDlqMeta(
            String notificationId,
            String requestId,
            UUID tenantId,
            String userId,
            NotificationType channel
    ) {
    }
}
