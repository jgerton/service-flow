package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class AuthenticationFailedException extends ApiException {

    public AuthenticationFailedException() {
        super(ErrorCode.AUTHENTICATION_FAILED, "The supplied credentials are invalid.");
    }
}
