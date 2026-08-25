package com.jon.serviceflow.common.api;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed", "validation-failed"),
    AUTHENTICATION_FAILED(HttpStatus.UNAUTHORIZED, "Authentication failed", "authentication-failed"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied", "access-denied"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found", "resource-not-found"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email already exists", "email-already-exists"),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "Invalid status transition", "invalid-status-transition"),
    TECHNICIAN_INACTIVE(HttpStatus.CONFLICT, "Technician inactive", "technician-inactive"),
    CUSTOMER_INACTIVE(HttpStatus.CONFLICT, "Customer inactive", "customer-inactive"),
    TECHNICIAN_SKILL_MISMATCH(HttpStatus.CONFLICT, "Technician skill mismatch", "technician-skill-mismatch"),
    TECHNICIAN_SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "Scheduling conflict", "scheduling-conflict"),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "Concurrent modification", "concurrent-modification"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", "internal-error");

    private final HttpStatus status;
    private final String title;
    private final String typeSlug;

    ErrorCode(HttpStatus status, String title, String typeSlug) {
        this.status = status;
        this.title = title;
        this.typeSlug = typeSlug;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    public String typeSlug() {
        return typeSlug;
    }
}
