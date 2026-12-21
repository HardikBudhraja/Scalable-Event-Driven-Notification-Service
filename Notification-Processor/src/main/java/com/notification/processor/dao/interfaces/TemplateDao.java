package com.notification.processor.dao.interfaces;

import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.notification.processor.models.entity.Template;

public interface TemplateDao {

    Optional<Template> findByTenantIdAndTemplateName(String tenantId, String templateName);

    Template save(Template template);

	Page<Template> filterTemplates(Example<Template> example, Pageable pageable);

    Optional<Template> findByTenantIdAndId(String currentTenantId, String id);

    void deleteTemplateById(String id, final Supplier<? extends RuntimeException> exceptionHandler);

}
