package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class InactiveWorkOrderCustomerException extends ApiException {

    public InactiveWorkOrderCustomerException() {
        super(ErrorCode.CUSTOMER_INACTIVE, "An inactive customer cannot receive new work.");
    }
}
