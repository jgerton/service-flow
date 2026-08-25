package com.jon.serviceflow.customer.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class CustomerEmailAlreadyExistsException extends ApiException {

    public CustomerEmailAlreadyExistsException() {
        super(ErrorCode.EMAIL_ALREADY_EXISTS, "A customer with that email already exists.");
    }
}
