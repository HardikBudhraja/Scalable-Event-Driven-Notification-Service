package com.notification.api.exception.handler;

import java.util.HashMap;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.notification.common.exception.AbstractException;
import com.notification.common.exception.ResourceNotFoundException;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.ApiResponse;
import com.notification.common.web.ResponseHandler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final ResponseHandler responseHandler;

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFoundException(final ResourceNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getErrorMessage());
        return handleAbstractException(ex, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(final ValidationException ex) {
        log.warn("Validation failed: {}", ex.getErrorMessage());
        return handleAbstractException(ex, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleMethodArgumentNotValidException(
            final MethodArgumentNotValidException ex
    ) {
        Map<String, String> errors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        log.warn("Request field validation failed: {}", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.failure(
                        HttpStatus.BAD_REQUEST.value(),
                        errors.toString(),
                        com.notification.common.utils.CommonUtils.getCurrentTraceId()
                ));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateKeyException(final DuplicateKeyException ex) {
        log.warn("Duplicate resource conflict: {}", ex.getMessage());
        return responseHandler.failure("Resource already exists", HttpStatus.CONFLICT);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(final Exception ex) {
        log.error("Unhandled exception occurred", ex);
        return responseHandler.failure(
                "Something went wrong, please try again later",
                HttpStatus.INTERNAL_SERVER_ERROR
        );
    }

    private ResponseEntity<ApiResponse<Void>> handleAbstractException(
            final AbstractException ex,
            final HttpStatus defaultStatus
    ) {
        Integer code = ex.getStatusCode();
        HttpStatus resolvedHttpStatus = code != null ? HttpStatus.resolve(code) : null;
        HttpStatus httpStatus = resolvedHttpStatus != null ? resolvedHttpStatus : defaultStatus;
        return responseHandler.failure(ex.getErrorMessage(), httpStatus, code);
    }
}
