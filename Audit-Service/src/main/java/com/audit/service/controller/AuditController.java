package com.audit.service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.audit.service.models.response.PagedAuditResponse;
import com.audit.service.services.interfaces.AuditService;
import com.notification.common.models.ApiResponse;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;
import com.notification.common.web.ResponseHandler;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/audits")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;
    private final ResponseHandler responseHandler;

    @GetMapping("/{notificationId}")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> getTimeline(@PathVariable final String notificationId) {
        return responseHandler.ok(auditService.getTimeline(notificationId));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedAuditResponse>> searchAudits(
            @RequestParam(required = false) final UUID tenantId,
            @RequestParam(required = false) final String userId,
            @RequestParam(required = false) final AuditStage stage,
            @RequestParam(required = false) final NotificationType channel,
            @RequestParam(required = false) final String notificationId,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size
    ) {
        return responseHandler.ok(
                auditService.searchAudits(tenantId, userId, stage, channel, notificationId, page, size)
        );
    }
}
