package com.notification.common.models;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record NotificationEvent(
        String eventId,
        String notificationId,
        String requestId,
        UUID tenantId,
        String userId,
        NotificationType channel,
        String templateId,
        String recipient,
        String subject,
        String renderedMessage,
        Map<String, Object> variables,
        Instant createdAt
) {

    public static NotificationEvent fromIngest(
            final IngestTopicDTO ingest,
            final String notificationId,
            final String renderedMessage
    ) {
        return new NotificationEvent(
                UUID.randomUUID().toString(),
                notificationId,
                ingest.getRequestId(),
                ingest.getTenantId(),
                ingest.getUserId(),
                ingest.getNotificationType(),
                ingest.getTemplateId(),
                ingest.getRecipient(),
                ingest.getSubject(),
                renderedMessage,
                ingest.getDynamicVariables(),
                Instant.now()
        );
    }
}
