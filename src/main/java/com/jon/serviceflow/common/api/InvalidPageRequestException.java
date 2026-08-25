package com.jon.serviceflow.common.api;

public final class InvalidPageRequestException extends IllegalArgumentException {

    private final String field;

    public InvalidPageRequestException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
