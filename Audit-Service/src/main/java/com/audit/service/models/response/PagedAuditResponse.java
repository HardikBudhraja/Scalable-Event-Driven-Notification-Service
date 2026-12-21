package com.audit.service.models.response;

import java.util.List;

import com.notification.common.models.AuditEvent;

public record PagedAuditResponse(
        List<AuditEvent> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {
}
