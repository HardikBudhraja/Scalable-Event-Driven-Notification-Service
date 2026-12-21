package com.audit.service.dao.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.audit.service.models.entity.NotificationAudit;

public interface NotificationAuditRepository extends MongoRepository<NotificationAudit, String> {

    List<NotificationAudit> findByNotificationIdOrderByOccurredAtAsc(String notificationId);
}
