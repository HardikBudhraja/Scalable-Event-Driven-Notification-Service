package com.audit.service.models.entity;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;

import lombok.Data;

@Data
@Document(collection = "notification_audits")
@CompoundIndexes({
    @CompoundIndex(name = "idx_audit_notif_occurred", def = "{'notificationId': 1, 'occurredAt': 1}"),
    @CompoundIndex(name = "idx_audit_tenant_user_stage_occurred", def = "{'tenantId': 1, 'userId': 1, 'stage': 1, 'occurredAt': -1}")
})
public class NotificationAudit {

    @Id
    private String eventId;

    private String notificationId;
    private String requestId;
    private UUID tenantId;
    private String userId;
    private NotificationType channel;
    private AuditStage stage;
    private String serviceName;
    private String details;
    private String errorMessage;
    private Instant occurredAt;

    public static NotificationAudit fromEvent(final AuditEvent event) {
        NotificationAudit doc = new NotificationAudit();
        doc.setEventId(event.eventId());
        doc.setNotificationId(event.notificationId());
        doc.setRequestId(event.requestId());
        doc.setTenantId(event.tenantId());
        doc.setUserId(event.userId());
        doc.setChannel(event.channel());
        doc.setStage(event.stage());
        doc.setServiceName(event.serviceName());
        doc.setDetails(event.details());
        doc.setErrorMessage(event.errorMessage());
        doc.setOccurredAt(event.occurredAt() != null ? event.occurredAt() : Instant.now());
        return doc;
    }

    public AuditEvent toEvent() {
        return new AuditEvent(
                eventId,
                notificationId,
                requestId,
                tenantId,
                userId,
                channel,
                stage,
                serviceName,
                details,
                errorMessage,
                occurredAt
        );
    }
}
