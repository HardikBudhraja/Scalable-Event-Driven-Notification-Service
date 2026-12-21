package com.notification.api.services.impl;

import static com.notification.common.utils.CommonUtils.getCurrentTenantId;
import static com.notification.common.utils.CommonUtils.isNotEmpty;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.notification.api.dao.interfaces.TemplateDao;
import com.notification.api.models.entity.Template;
import com.notification.api.models.request.TemplateFilterRequest;
import com.notification.api.models.request.TemplateRequest;
import com.notification.api.models.request.UpdateTemplateRequest;
import com.notification.api.models.response.FilterTemplateResponse;
import com.notification.api.models.response.TemplateResponse;
import com.notification.api.models.response.TemplateResponseDTO;
import com.notification.api.services.interfaces.TemplateService;
import com.notification.common.constants.ErrorConstants;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;
import com.notification.common.utils.CommonUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
class TemplateServiceImpl implements TemplateService {

    private final TemplateDao templateDao;

    @Override
    public TemplateResponse createTemplate(TemplateRequest templateRequest) {
        templateDao.findByTenantIdAndTemplateName(getCurrentTenantId(), templateRequest.getName()).ifPresent(template -> {
            throw new ValidationException(ErrorConstants.TEMPLATE_ALREADY_EXISTS_ERROR, HttpStatus.BAD_REQUEST.value());
        });

        Template template = new Template();
        template.setId(CommonUtils.generateUUID());
        template.setTenantId(UUID.fromString(getCurrentTenantId()));

        BeanUtils.copyProperties(templateRequest, template);

        template.entityCreated();
        templateDao.save(template);
        return new TemplateResponse(template);
    }

    @Override
    public FilterTemplateResponse findAllTemplates(TemplateFilterRequest filterRequest) {
        NotificationContextHolder.ignoreTenantIdInjection();
        Page<Template> data = templateDao.filterTemplates(filterRequest.buildSearchItem(), filterRequest.buildPageRequest());
        List<TemplateResponseDTO> templateResponses = data.stream().map(TemplateResponseDTO::new).collect(Collectors.toList());
        return new FilterTemplateResponse(templateResponses, data.hasNext(), data.getTotalElements());
    }

    @Override
    public TemplateResponse updateTemplate(String id, UpdateTemplateRequest templateRequest) {
        Template template = getTemplateForCurrentTenant(id);

        if(isNotEmpty(templateRequest.getMessageTemplate())){
            template.setMessageTemplate(templateRequest.getMessageTemplate());
        }

        if(isNotEmpty(templateRequest.getName())){
            templateDao.findByTenantIdAndTemplateName(getCurrentTenantId(), templateRequest.getName()).ifPresent(existingTemplate -> {
                            throw new ValidationException(ErrorConstants.TEMPLATE_ALREADY_EXISTS_ERROR, HttpStatus.BAD_REQUEST.value());
                        });
            template.setName(templateRequest.getName());
        }

        if(isNotEmpty(templateRequest.getVariables())){
            template.setVariables(templateRequest.getVariables());
        }

        template.entityUpdated();

        templateDao.save(template);
        return new TemplateResponse(template);
                
    }

    @Override
    public void deleteTemplate(String id) {
        templateDao.deleteTemplateById(id, ()-> new ValidationException(ErrorConstants.TEMPLATE_NOT_FOUND_ERROR, HttpStatus.NOT_FOUND.value()));
    }

    private Template getTemplateForCurrentTenant(String id) {
        return templateDao.findByTenantIdAndId(getCurrentTenantId(), id)
                .orElseThrow(() -> new ValidationException(ErrorConstants.TEMPLATE_NOT_FOUND_ERROR, HttpStatus.NOT_FOUND.value()));
    }
}
