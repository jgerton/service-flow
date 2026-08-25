package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class AuthorizationDeniedException extends ApiException {

    public AuthorizationDeniedException() {
        super(ErrorCode.ACCESS_DENIED, "You do not have permission to perform this operation.");
    }
}
