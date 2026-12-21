package com.notification.processor.dao.impl;

import static com.notification.common.utils.CommonUtils.getCurrentTenantId;
import static com.notification.common.utils.CommonUtils.isNotEmpty;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.notification.processor.dao.interfaces.CacheService;
import com.notification.processor.dao.interfaces.TemplateDao;
import com.notification.processor.dao.repository.TemplateRepository;
import com.notification.processor.models.entity.Template;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service 
@Slf4j
@RequiredArgsConstructor 
class TemplateDaoImpl implements TemplateDao {
    
        private final TemplateRepository templateRepository;
        private final CacheService cacheService;

        @Override
        public Optional<Template> findByTenantIdAndTemplateName(final String tenantId, final String templateName) {
            return cacheService.getByName(tenantId, templateName, Template.class)
                    .or(()->
                        templateRepository.findByNameIgnoreCaseAndTenantId(templateName, UUID.fromString(tenantId))
                        .map(template-> {
                            cacheService.putByName(tenantId, templateName, template);
                            return template;
                        })
                    );
            
        }

        @Override
        public Optional<Template> findByTenantIdAndId(String currentTenantId, String id) {
            return cacheService.getById(currentTenantId, id, Template.class)
                    .or(()-> 
                        templateRepository.findByIdAndTenantId(UUID.fromString(id), UUID.fromString(currentTenantId))
                        .map(template->{
                            cacheService.putById(currentTenantId, id, template);
                            return template;
                        })
                    );
        }

        @Override
        public Template save(final Template template) {
            cacheService.putById(template.getTenantId().toString(), template.getId().toString(), template);
            cacheService.putByName(template.getTenantId().toString(), template.getName(), template);
            return templateRepository.save(template);
        }

        @Override
        public Page<Template> filterTemplates(final Example<Template> example, final Pageable pageable) {
            return templateRepository.findAll(example, pageable);
        }
        
        @Override
        public void deleteTemplateById(final String id, final Supplier<? extends RuntimeException> exceptionHandler) {

            findByTenantIdAndId(getCurrentTenantId(), id).ifPresentOrElse(template->{
                cacheService.deleteById(template.getTenantId().toString(), template.getId().toString());
                cacheService.deleteByName(template.getTenantId().toString(), template.getName());
                templateRepository.deleteById(UUID.fromString(id));
            }, ()->{
                 if(isNotEmpty(exceptionHandler)) {
                    throw exceptionHandler.get();
                 }
            });


        }
}
