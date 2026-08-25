package com.jon.serviceflow.common.api;

import java.util.Map;
import java.util.Objects;

public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Map<String, Object> properties;

    public ApiException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, Map.of());
    }

    public ApiException(ErrorCode errorCode, String detail, Map<String, ?> properties) {
        super(detail);
        this.errorCode = Objects.requireNonNull(errorCode);
        this.properties = Map.copyOf(Objects.requireNonNull(properties));
        if (errorCode == ErrorCode.INTERNAL_ERROR || errorCode == ErrorCode.VALIDATION_FAILED) {
            throw new IllegalArgumentException("Use a specific handler for " + errorCode);
        }
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public Map<String, Object> properties() {
        return properties;
    }
}
