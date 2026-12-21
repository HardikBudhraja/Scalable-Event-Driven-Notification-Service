package com.notification.api.filters;

import java.io.IOException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.notification.api.pubsub.publisher.GenericPublisher;
import com.notification.api.ratelimit.RateLimitDecision;
import com.notification.api.ratelimit.interfaces.RateLimiterService;
import com.notification.common.models.ApiResponse;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.utils.CommonUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

// Runs after auth filter so tenantId and requestId are already set
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String NOTIFICATION_PATH = "/api/v1/notification";
    private static final String HEADER_USER_ID = "x-user-id";

    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;
    private final GenericPublisher genericPublisher;
    private final boolean enabled;

    public RateLimitFilter(
            final RateLimiterService rateLimiterService,
            final ObjectMapper objectMapper,
            final GenericPublisher genericPublisher,
            @Value("${rate-limit.enabled:true}") final boolean enabled
    ) {
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
        this.genericPublisher = genericPublisher;
        this.enabled = enabled;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String path = request.getRequestURI();
        return path == null || !path.startsWith(NOTIFICATION_PATH) || !"POST".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain
    ) throws ServletException, IOException {
        String tenantId = CommonUtils.getCurrentTenantId();
        String userId = request.getHeader(HEADER_USER_ID);
        String subject = CommonUtils.isNotEmpty(userId) ? userId.trim() : "global";
        String bucketKey = "rl:" + (tenantId != null ? tenantId : "anonymous") + ":" + subject;

        RateLimitDecision decision = rateLimiterService.tryConsume(bucketKey);
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remainingTokens()));

        if (!decision.allowed()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            String errorMsg = "Rate limit exceeded. Retry after " + decision.retryAfterSeconds() + "s";
            ApiResponse<Void> body = ApiResponse.failure(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    errorMsg,
                    CommonUtils.getCurrentTraceId()
            );
            response.getWriter().write(objectMapper.writeValueAsString(body));

            emitRateLimitedAuditSafely(tenantId, userId, errorMsg);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void emitRateLimitedAuditSafely(final String tenantId, final String userId, final String details) {
        try {
            UUID parsedTenant = parseUuidOrNull(tenantId);
            String requestId = CommonUtils.getCurrentTraceId();
            genericPublisher.sendDataToAudit(AuditEvent.failure(
                    requestId,
                    requestId,
                    parsedTenant,
                    userId,
                    null,
                    AuditStage.RATE_LIMITED,
                    "Notification-API-Service",
                    details,
                    "HTTP 429 Too Many Requests"
            ));
        } catch (Exception ex) {
            log.debug("Skipped emitting RATE_LIMITED audit event: {}", ex.getMessage());
        }
    }

    private UUID parseUuidOrNull(final String raw) {
        if (CommonUtils.isEmpty(raw)) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
