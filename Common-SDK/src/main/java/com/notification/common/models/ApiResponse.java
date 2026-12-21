package com.notification.common.models;

import java.time.Instant;

public record ApiResponse<T>(
        boolean success,
        T data,
        Integer code,
        String errorMessage,
        String requestId,
        Instant timestamp
) {

    public static <T> ApiResponse<T> success(final T data, final int code, final String requestId) {
        return new ApiResponse<>(true, data, code, null, requestId, Instant.now());
    }

    public static <T> ApiResponse<T> failure(final int code, final String errorMessage, final String requestId) {
        return new ApiResponse<>(false, null, code, errorMessage, requestId, Instant.now());
    }
}
