package com.notification.common;

import static com.notification.common.constants.ApplicationConstants.X_CORRELATION_ID;
import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.notification.common.autoconfigure.CommonWebAutoConfiguration;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.ApiResponse;
import com.notification.common.utils.CommonUtils;
import com.notification.common.web.CorrelationIdFilter;
import com.notification.common.web.ResponseHandler;

class CommonWebSdkTests {

    private final ResponseHandler responseHandler = new ResponseHandler();

    @RestController
    static class SampleController {
        private final ResponseHandler handler = new ResponseHandler();

        @GetMapping("/ok")
        ResponseEntity<ApiResponse<String>> ok() {
            return handler.ok("hello");
        }

        @GetMapping("/fail")
        ResponseEntity<ApiResponse<String>> fail() {
            throw new ValidationException("invalid payload", 4001);
        }
    }

    @RestControllerAdvice
    static class SampleAdvice {
        private final ResponseHandler handler = new ResponseHandler();
        static String capturedMdcDuringFailure;

        @ExceptionHandler(ValidationException.class)
        ResponseEntity<ApiResponse<Void>> handle(ValidationException ex) {
            capturedMdcDuringFailure = CommonUtils.getCurrentTraceId();
            return handler.failure(ex.getErrorMessage(), HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }
    }

    @Test
    void correlationFilterPropagatesTraceIdInSuccessAndFailureAndClearsMdc() throws Exception {
        SampleAdvice.capturedMdcDuringFailure = null;
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SampleController())
                .setControllerAdvice(new SampleAdvice())
                .addFilters(new CorrelationIdFilter())
                .build();

        mockMvc.perform(get("/ok"))
                .andExpect(status().isOk())
                .andExpect(header().exists(X_CORRELATION_ID))
                .andExpect(header().exists(X_REQUEST_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("hello"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.requestId").isNotEmpty());

        mockMvc.perform(get("/fail").header(X_CORRELATION_ID, "corr-abc-123"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(X_CORRELATION_ID, "corr-abc-123"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.code").value(4001))
                .andExpect(jsonPath("$.errorMessage").value("invalid payload"))
                .andExpect(jsonPath("$.requestId").value("corr-abc-123"));

        assertThat(SampleAdvice.capturedMdcDuringFailure).isEqualTo("corr-abc-123");
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void responseHandlerFallsBackToHttpStatusWhenBusinessCodeIsNull() {
        ResponseEntity<ApiResponse<Object>> response = responseHandler.failure("missing", HttpStatus.NOT_FOUND, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(404);
        assertThat(response.getBody().success()).isFalse();
    }

    @Test
    void autoConfigurationRegistersOnlyForServletWebApps() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CommonWebAutoConfiguration.class))
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(ResponseHandler.class);
                    assertThat(ctx).hasBean("correlationIdFilterRegistration");
                });

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CommonWebAutoConfiguration.class))
                .run(ctx -> {
                    assertThat(ctx).doesNotHaveBean(ResponseHandler.class);
                    assertThat(ctx).doesNotHaveBean("correlationIdFilterRegistration");
                });
    }
}
