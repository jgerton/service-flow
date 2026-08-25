package com.jon.serviceflow.common.api;

public final class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resourceName, Object identifier) {
        super(ErrorCode.RESOURCE_NOT_FOUND, resourceName + " " + identifier + " was not found.");
    }
}
