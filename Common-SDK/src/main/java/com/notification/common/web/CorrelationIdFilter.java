package com.notification.common.web;

import static com.notification.common.constants.ApplicationConstants.X_CORRELATION_ID;
import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;

import java.io.IOException;

import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import com.notification.common.utils.CommonUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Assigns a request/correlation ID to every HTTP request and cleans up MDC after the chain finishes
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        // Keep the ID in MDC even on /error dispatches
        return false;
    }

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = resolveCorrelationId(request);
        MDC.put(X_REQUEST_ID, correlationId);
        response.setHeader(X_CORRELATION_ID, correlationId);
        response.setHeader(X_REQUEST_ID, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(X_REQUEST_ID);
        }
    }

    private String resolveCorrelationId(final HttpServletRequest request) {
        String incomingCorrelation = request.getHeader(X_CORRELATION_ID);
        if (CommonUtils.isNotEmpty(incomingCorrelation)) {
            return incomingCorrelation.trim();
        }
        String incomingRequestId = request.getHeader(X_REQUEST_ID);
        if (CommonUtils.isNotEmpty(incomingRequestId)) {
            return incomingRequestId.trim();
        }
        return CommonUtils.generateUUID().toString();
    }
}
