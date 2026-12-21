package com.notification.common.utils;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.util.ObjectUtils;

import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;

public final class CommonUtils {

    private static final Pattern TEMPLATE_PATTERN = Pattern.compile("\\{([A-Za-z0-9_]+)}");

    private CommonUtils() {
    }

    public static long getCurrentTimeInMillis() {
        return System.currentTimeMillis();
    }

    public static boolean isNotEmpty(final Object obj) {
        return !ObjectUtils.isEmpty(obj);
    }

    public static boolean isEmpty(final Object obj) {
        return ObjectUtils.isEmpty(obj);
    }

    public static UUID generateUUID() {
        return UUID.randomUUID();
    }

    public static String getCurrentTenantId() {
        NotificationContext context = NotificationContextHolder.getContext();
        return context != null ? context.tenantId() : null;
    }

    public static String getCurrentTraceId() {
        return MDC.get(X_REQUEST_ID);
    }

    public static Set<String> extractDynamicVariables(final String template) {
        Set<String> variables = new HashSet<>();
        if (isEmpty(template)) {
            return variables;
        }
        Matcher matcher = TEMPLATE_PATTERN.matcher(template);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        return variables;
    }

    // Replaces {varName} placeholders in one pass; quoteReplacement keeps '$' and '\' characters safe
    public static String renderTemplate(final String template, final Map<String, Object> dynamicVariables) {
        if (isEmpty(template)) {
            throw new ValidationException("Message template cannot be empty");
        }
        Matcher matcher = TEMPLATE_PATTERN.matcher(template);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            Object val = dynamicVariables != null ? dynamicVariables.get(key) : null;
            if (val == null) {
                throw new ValidationException("Missing dynamic variable: " + key);
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(String.valueOf(val)));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }
}
