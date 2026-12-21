package com.notification.api;

import static com.notification.common.constants.ApplicationConstants.X_CORRELATION_ID;
import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static com.notification.common.constants.ApplicationConstants.X_TENANT_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.notification.api.controller.notification.NotificationController;
import com.notification.api.filters.NotificationAuthFilter;
import com.notification.api.filters.RateLimitFilter;
import com.notification.api.pubsub.publisher.GenericPublisher;
import com.notification.api.ratelimit.RateLimitDecision;
import com.notification.api.ratelimit.impl.Bucket4jRedisRateLimiterService;
import com.notification.api.ratelimit.interfaces.RateLimiterService;
import com.notification.api.services.interfaces.NotificationService;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.web.CorrelationIdFilter;
import com.notification.common.web.ResponseHandler;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class RateLimitFilterTests {

    private final NotificationService notificationService = Mockito.mock(NotificationService.class);
    private final GenericPublisher genericPublisher = Mockito.mock(GenericPublisher.class);
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private MockMvc buildMockMvc(final RateLimiterService rateLimiterService) {
        return MockMvcBuilders
                .standaloneSetup(new NotificationController(notificationService, new ResponseHandler()))
                .addFilters(
                        new CorrelationIdFilter(),
                        new NotificationAuthFilter(),
                        new RateLimitFilter(rateLimiterService, objectMapper, genericPublisher, true)
                )
                .build();
    }

    @Test
    void allowedRequestSetsRemainingHeaderAndSucceeds() throws Exception {
        RateLimiterService limiter = Mockito.mock(RateLimiterService.class);
        when(limiter.tryConsume("rl:11111111-1111-1111-1111-111111111111:user-7"))
                .thenReturn(new RateLimitDecision(true, 19, 0));

        MockMvc mockMvc = buildMockMvc(limiter);
        mockMvc.perform(post("/api/v1/notification")
                        .header(X_TENANT_ID, "11111111-1111-1111-1111-111111111111")
                        .header("x-user-id", "user-7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":\"tpl-1\",\"notificationType\":\"EMAIL\",\"dynamicVariables\":{\"a\":\"b\"}}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "19"))
                .andExpect(jsonPath("$.success").value(true));

        assertThat(MDC.get(X_REQUEST_ID)).isNull();
        assertThat(NotificationContextHolder.getContext()).isNull();
    }

    @Test
    void exceededBucketReturns429WithRetryAfterAndApiResponseEnvelope() throws Exception {
        RateLimiterService limiter = Mockito.mock(RateLimiterService.class);
        when(limiter.tryConsume(anyString())).thenReturn(new RateLimitDecision(false, 0, 12));

        MockMvc mockMvc = buildMockMvc(limiter);
        mockMvc.perform(post("/api/v1/notification")
                        .header(X_TENANT_ID, "11111111-1111-1111-1111-111111111111")
                        .header(X_CORRELATION_ID, "rl-corr-429")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":\"tpl-1\",\"notificationType\":\"EMAIL\",\"dynamicVariables\":{\"a\":\"b\"}}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "12"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(header().string(X_CORRELATION_ID, "rl-corr-429"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(429))
                .andExpect(jsonPath("$.requestId").value("rl-corr-429"));
    }

    @Test
    void failOpenAllowsRequestWhenRedisIsUnreachable() {
        Bucket4jRedisRateLimiterService service = new Bucket4jRedisRateLimiterService(
                "127.0.0.1", 65432, 20, 20, 60, true
        );
        try {
            RateLimitDecision decision = service.tryConsume("rl:test:user");
            assertThat(decision.allowed()).isTrue();
            assertThat(decision.remainingTokens()).isEqualTo(20);
        } finally {
            service.shutdown();
        }
    }
}
