package com.audit.service.services.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import com.audit.service.dao.repository.NotificationAuditRepository;
import com.audit.service.models.entity.NotificationAudit;
import com.audit.service.models.response.PagedAuditResponse;
import com.audit.service.services.interfaces.AuditService;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;
import com.notification.common.utils.CommonUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationAuditRepository auditRepository;
    private final MongoTemplate mongoTemplate;

    @Override
    public void recordEvent(final AuditEvent event) {
        if (event == null || CommonUtils.isEmpty(event.eventId())) {
            throw new ValidationException("AuditEvent and eventId are required");
        }
        if (auditRepository.existsById(event.eventId())) {
            log.debug("Skipping duplicate AuditEvent eventId={}", event.eventId());
            return;
        }
        try {
            auditRepository.save(NotificationAudit.fromEvent(event));
            log.info("Recorded audit eventId={} notificationId={} stage={}",
                    event.eventId(), event.notificationId(), event.stage());
        } catch (DuplicateKeyException ignored) {
            // Same event was already saved by another retry/thread
            log.debug("Concurrent duplicate AuditEvent ignored eventId={}", event.eventId());
        }
    }

    @Override
    public List<AuditEvent> getTimeline(final String notificationId) {
        if (CommonUtils.isEmpty(notificationId)) {
            throw new ValidationException("notificationId is required");
        }
        return auditRepository.findByNotificationIdOrderByOccurredAtAsc(notificationId.trim())
                .stream()
                .map(NotificationAudit::toEvent)
                .toList();
    }

    @Override
    public PagedAuditResponse searchAudits(
            final UUID tenantId,
            final String userId,
            final AuditStage stage,
            final NotificationType channel,
            final String notificationId,
            final int page,
            final int size
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt"));

        Query query = buildFilterQuery(tenantId, userId, stage, channel, notificationId);
        long totalElements = mongoTemplate.count(query, NotificationAudit.class);

        query.with(pageable);
        List<AuditEvent> items = mongoTemplate.find(query, NotificationAudit.class)
                .stream()
                .map(NotificationAudit::toEvent)
                .toList();

        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        boolean hasNext = safePage + 1 < totalPages;
        return new PagedAuditResponse(items, safePage, safeSize, totalElements, totalPages, hasNext);
    }

    private Query buildFilterQuery(
            final UUID tenantId,
            final String userId,
            final AuditStage stage,
            final NotificationType channel,
            final String notificationId
    ) {
        List<Criteria> filters = new ArrayList<>();
        if (tenantId != null) {
            filters.add(Criteria.where("tenantId").is(tenantId));
        }
        if (CommonUtils.isNotEmpty(userId)) {
            filters.add(Criteria.where("userId").is(userId.trim()));
        }
        if (stage != null) {
            filters.add(Criteria.where("stage").is(stage));
        }
        if (channel != null) {
            filters.add(Criteria.where("channel").is(channel));
        }
        if (CommonUtils.isNotEmpty(notificationId)) {
            filters.add(Criteria.where("notificationId").is(notificationId.trim()));
        }

        Query query = new Query();
        if (!filters.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(filters));
        }
        return query;
    }
}
