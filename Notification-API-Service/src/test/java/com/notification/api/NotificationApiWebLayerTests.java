package com.notification.api;

import static com.notification.common.constants.ApplicationConstants.X_CORRELATION_ID;
import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static com.notification.common.constants.ApplicationConstants.X_TENANT_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.notification.api.controller.notification.NotificationController;
import com.notification.api.controller.template.TemplateController;
import com.notification.api.exception.handler.GlobalExceptionHandler;
import com.notification.api.filters.NotificationAuthFilter;
import com.notification.api.models.response.TemplateResponse;
import com.notification.api.services.interfaces.NotificationService;
import com.notification.api.services.interfaces.TemplateService;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;
import com.notification.common.web.CorrelationIdFilter;
import com.notification.common.web.ResponseHandler;

class NotificationApiWebLayerTests {

    private final TemplateService templateService = Mockito.mock(TemplateService.class);
    private final NotificationService notificationService = Mockito.mock(NotificationService.class);
    private final ResponseHandler responseHandler = new ResponseHandler();

    private MockMvc buildMockMvc() {
        return MockMvcBuilders
                .standaloneSetup(
                        new TemplateController(templateService, responseHandler),
                        new NotificationController(notificationService, responseHandler)
                )
                .setControllerAdvice(new GlobalExceptionHandler(responseHandler))
                .addFilters(new CorrelationIdFilter(), new NotificationAuthFilter())
                .build();
    }

    @Test
    void missingTenantHeaderReturnsUnauthorizedAndClearsMdc() throws Exception {
        MockMvc mockMvc = buildMockMvc();

        mockMvc.perform(post("/api/v1/template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"otp\",\"variables\":{\"code\":\"code\"},\"messageTemplate\":\"Hi {code}\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(X_CORRELATION_ID));

        assertThat(MDC.get(X_REQUEST_ID)).isNull();
        assertThat(NotificationContextHolder.getContext()).isNull();
    }

    @Test
    void invalidTenantUuidReturnsBadRequestAndClearsMdc() throws Exception {
        MockMvc mockMvc = buildMockMvc();

        mockMvc.perform(post("/api/v1/template")
                        .header(X_TENANT_ID, "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"otp\",\"variables\":{\"code\":\"code\"},\"messageTemplate\":\"Hi {code}\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().exists(X_CORRELATION_ID))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        assertThat(MDC.get(X_REQUEST_ID)).isNull();
        assertThat(NotificationContextHolder.getContext()).isNull();
    }

    @Test
    void createTemplateReturnsApiResponseEnvelopeWithCorrelationId() throws Exception {
        when(templateService.createTemplate(any())).thenReturn(new TemplateResponse("tpl-1", "otp"));
        MockMvc mockMvc = buildMockMvc();

        mockMvc.perform(post("/api/v1/template")
                        .header(X_TENANT_ID, "11111111-1111-1111-1111-111111111111")
                        .header(X_CORRELATION_ID, "req-create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"otp\",\"variables\":{\"code\":\"code\"},\"messageTemplate\":\"Hi {code}\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(X_CORRELATION_ID, "req-create-1"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value("tpl-1"))
                .andExpect(jsonPath("$.data.name").value("otp"))
                .andExpect(jsonPath("$.requestId").value("req-create-1"))
                .andExpect(jsonPath("$.errorMessage").doesNotExist());

        assertThat(MDC.get(X_REQUEST_ID)).isNull();
        assertThat(NotificationContextHolder.getContext()).isNull();
    }

    @Test
    void validationExceptionReturnsStructuredFailureEnvelopeAndCleansContext() throws Exception {
        when(templateService.createTemplate(any()))
                .thenThrow(new ValidationException("Template already exists", HttpStatus.BAD_REQUEST.value()));
        MockMvc mockMvc = buildMockMvc();

        mockMvc.perform(post("/api/v1/template")
                        .header(X_TENANT_ID, "11111111-1111-1111-1111-111111111111")
                        .header(X_CORRELATION_ID, "req-fail-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"otp\",\"variables\":{\"code\":\"code\"},\"messageTemplate\":\"Hi {code}\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(X_CORRELATION_ID, "req-fail-1"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.errorMessage").value("Template already exists"))
                .andExpect(jsonPath("$.requestId").value("req-fail-1"));

        assertThat(MDC.get(X_REQUEST_ID)).isNull();
        assertThat(NotificationContextHolder.getContext()).isNull();
    }
}
