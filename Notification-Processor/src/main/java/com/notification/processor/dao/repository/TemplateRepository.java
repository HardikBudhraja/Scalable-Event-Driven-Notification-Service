package com.notification.processor.dao.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.notification.processor.models.entity.Template;

public interface TemplateRepository extends MongoRepository<Template, UUID>{

    Optional<Template>findByNameIgnoreCaseAndTenantId(String name, UUID tenantId);

    Optional<Template> findByIdAndTenantId(UUID id, UUID tenantId);
}
