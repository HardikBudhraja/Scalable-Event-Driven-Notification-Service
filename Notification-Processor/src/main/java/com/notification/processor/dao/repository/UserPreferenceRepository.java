package com.notification.processor.dao.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.notification.processor.models.entity.UserPreference;

public interface UserPreferenceRepository extends MongoRepository<UserPreference, UUID> {

    Optional<UserPreference> findByTenantIdAndUserId(UUID tenantId, String userId);
}
