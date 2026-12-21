package com.notification.common.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.notification.common.models.ApiResponse;
import com.notification.common.utils.CommonUtils;

public class ResponseHandler {

    public <T> ResponseEntity<ApiResponse<T>> ok(final T data) {
        return ok(data, HttpStatus.OK);
    }

    public <T> ResponseEntity<ApiResponse<T>> ok(final T data, final HttpStatus status) {
        return ok(data, status, status.value());
    }

    public <T> ResponseEntity<ApiResponse<T>> ok(final T data, final HttpStatus status, final int businessCode) {
        ApiResponse<T> body = ApiResponse.success(data, businessCode, CommonUtils.getCurrentTraceId());
        return ResponseEntity.status(status).body(body);
    }

    public <T> ResponseEntity<ApiResponse<T>> created(final T data) {
        return ok(data, HttpStatus.CREATED);
    }

    // 204 responses must not include a body
    public ResponseEntity<Void> noContent() {
        return ResponseEntity.noContent().build();
    }

    public <T> ResponseEntity<ApiResponse<T>> failure(final String errorMessage, final HttpStatus httpStatus) {
        return failure(errorMessage, httpStatus, httpStatus.value());
    }

    public <T> ResponseEntity<ApiResponse<T>> failure(
            final String errorMessage,
            final HttpStatus httpStatus,
            final Integer businessCode
    ) {
        int resolvedCode = businessCode != null ? businessCode : httpStatus.value();
        ApiResponse<T> body = ApiResponse.failure(resolvedCode, errorMessage, CommonUtils.getCurrentTraceId());
        return ResponseEntity.status(httpStatus).body(body);
    }
}
