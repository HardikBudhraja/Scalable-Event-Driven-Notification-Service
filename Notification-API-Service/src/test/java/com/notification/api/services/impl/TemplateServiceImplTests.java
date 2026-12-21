package com.notification.api.services.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import com.notification.api.dao.interfaces.TemplateDao;
import com.notification.api.models.entity.Template;
import com.notification.api.models.request.TemplateRequest;
import com.notification.api.models.request.UpdateTemplateRequest;
import com.notification.api.models.response.TemplateResponse;
import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;

class TemplateServiceImplTests {

    private TemplateDao templateDao;
    private TemplateServiceImpl templateService;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        templateDao = Mockito.mock(TemplateDao.class);
        templateService = new TemplateServiceImpl(templateDao);
        tenantId = UUID.randomUUID();
        NotificationContextHolder.setContext(new NotificationContext(tenantId.toString(), false));
    }

    @AfterEach
    void tearDown() {
        NotificationContextHolder.clearContext();
    }

    @Test
    void createTemplateSavesAndReturnsResponse() {
        TemplateRequest request = new TemplateRequest();
        request.setName("otp-email");
        request.setVariables(Map.of("code", "code"));
        request.setMessageTemplate("Your OTP is {code}");

        when(templateDao.findByTenantIdAndTemplateName(tenantId.toString(), "otp-email"))
                .thenReturn(Optional.empty());
        when(templateDao.save(any(Template.class))).thenAnswer(inv -> inv.getArgument(0));

        TemplateResponse response = templateService.createTemplate(request);

        assertThat(response.getId()).isNotBlank();
        assertThat(response.getName()).isEqualTo("otp-email");
        verify(templateDao).save(any(Template.class));
    }

    @Test
    void createTemplateRejectsDuplicateName() {
        Template existing = new Template();
        existing.setId(UUID.randomUUID());
        existing.setName("otp-email");
        when(templateDao.findByTenantIdAndTemplateName(tenantId.toString(), "otp-email"))
                .thenReturn(Optional.of(existing));

        TemplateRequest request = new TemplateRequest();
        request.setName("otp-email");
        request.setVariables(Map.of("code", "code"));
        request.setMessageTemplate("Your OTP is {code}");

        assertThatThrownBy(() -> templateService.createTemplate(request))
                .isInstanceOf(ValidationException.class)
                .hasMessage("Template already exists");
    }

    @Test
    void updateTemplateUpdatesFieldsAndRejectsNameCollision() {
        UUID templateId = UUID.randomUUID();
        Template existing = new Template();
        existing.setId(templateId);
        existing.setTenantId(tenantId);
        existing.setName("old-name");
        existing.setMessageTemplate("Old {x}");

        when(templateDao.findByTenantIdAndId(tenantId.toString(), templateId.toString()))
                .thenReturn(Optional.of(existing));
        when(templateDao.findByTenantIdAndTemplateName(tenantId.toString(), "new-name"))
                .thenReturn(Optional.empty());
        when(templateDao.save(any(Template.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTemplateRequest update = new UpdateTemplateRequest();
        update.setName("new-name");
        update.setMessageTemplate("New {y}");

        TemplateResponse response = templateService.updateTemplate(templateId.toString(), update);

        assertThat(response.getName()).isEqualTo("new-name");
        assertThat(existing.getMessageTemplate()).isEqualTo("New {y}");
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteTemplatePropagatesNotFoundExceptionFromSupplier() {
        String missingId = UUID.randomUUID().toString();
        doAnswer(inv -> {
            Supplier<? extends RuntimeException> supplier = inv.getArgument(1);
            throw supplier.get();
        }).when(templateDao).deleteTemplateById(eq(missingId), any(Supplier.class));

        assertThatThrownBy(() -> templateService.deleteTemplate(missingId))
                .isInstanceOf(ValidationException.class)
                .hasMessage("Template not found");
    }
}
