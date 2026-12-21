package com.notification.common.models;

import java.time.Instant;
import java.util.UUID;

public record AuditEvent(
        String eventId,
        String notificationId,
        String requestId,
        UUID tenantId,
        String userId,
        NotificationType channel,
        AuditStage stage,
        String serviceName,
        String details,
        String errorMessage,
        Instant occurredAt
) {

    public static AuditEvent of(
            final String notificationId,
            final String requestId,
            final UUID tenantId,
            final String userId,
            final NotificationType channel,
            final AuditStage stage,
            final String serviceName,
            final String details
    ) {
        return new AuditEvent(
                UUID.randomUUID().toString(),
                notificationId,
                requestId,
                tenantId,
                userId,
                channel,
                stage,
                serviceName,
                details,
                null,
                Instant.now()
        );
    }

    public static AuditEvent failure(
            final String notificationId,
            final String requestId,
            final UUID tenantId,
            final String userId,
            final NotificationType channel,
            final AuditStage stage,
            final String serviceName,
            final String details,
            final String errorMessage
    ) {
        return new AuditEvent(
                UUID.randomUUID().toString(),
                notificationId,
                requestId,
                tenantId,
                userId,
                channel,
                stage,
                serviceName,
                details,
                errorMessage,
                Instant.now()
        );
    }
}
