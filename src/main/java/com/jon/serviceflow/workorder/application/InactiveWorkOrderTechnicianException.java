package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class InactiveWorkOrderTechnicianException extends ApiException {

    public InactiveWorkOrderTechnicianException() {
        super(ErrorCode.TECHNICIAN_INACTIVE, "An inactive technician cannot receive a work order.");
    }
}
