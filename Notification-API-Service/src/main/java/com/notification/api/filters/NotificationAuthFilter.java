package com.notification.api.filters;

import static com.notification.common.constants.ApplicationConstants.X_TENANT_ID;

import java.io.IOException;
import java.util.UUID;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.models.ApiResponse;
import com.notification.common.utils.CommonUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Validates x-tenant-id UUID on /api/** requests and stores it in ThreadLocal context
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class NotificationAuthFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain
    ) throws ServletException, IOException {
        boolean apiRequest = isValidApi(request.getRequestURI());
        if (apiRequest) {
            String tenantId = request.getHeader(X_TENANT_ID);
            if (CommonUtils.isEmpty(tenantId)) {
                writeError(response, HttpStatus.UNAUTHORIZED, "Missing x-tenant-id header");
                return;
            }
            String trimmedTenant = tenantId.trim();
            try {
                UUID.fromString(trimmedTenant);
            } catch (IllegalArgumentException ex) {
                writeError(response, HttpStatus.BAD_REQUEST, "Invalid x-tenant-id header: must be a valid UUID");
                return;
            }
            NotificationContextHolder.setContext(new NotificationContext(trimmedTenant, false));
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            if (apiRequest) {
                NotificationContextHolder.clearContext();
            }
        }
    }

    private void writeError(
            final HttpServletResponse response,
            final HttpStatus status,
            final String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String traceId = CommonUtils.getCurrentTraceId();
        String json = String.format(
                "{\"success\":false,\"data\":null,\"code\":%d,\"errorMessage\":\"%s\",\"requestId\":%s}",
                status.value(),
                message.replace("\"", "\\\""),
                traceId != null ? "\"" + traceId + "\"" : "null"
        );
        response.getWriter().write(json);
    }

    static boolean isValidApi(final String apiPath) {
        return apiPath != null && apiPath.startsWith("/api");
    }
}
