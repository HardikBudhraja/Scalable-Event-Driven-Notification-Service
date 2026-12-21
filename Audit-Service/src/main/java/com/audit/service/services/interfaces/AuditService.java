package com.audit.service.services.interfaces;

import java.util.List;
import java.util.UUID;

import com.audit.service.models.response.PagedAuditResponse;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;

public interface AuditService {

    void recordEvent(AuditEvent event);

    List<AuditEvent> getTimeline(String notificationId);

    PagedAuditResponse searchAudits(
            UUID tenantId,
            String userId,
            AuditStage stage,
            NotificationType channel,
            String notificationId,
            int page,
            int size
    );
}
