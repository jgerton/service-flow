package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class ConcurrentWorkOrderModificationException extends ApiException {

    public ConcurrentWorkOrderModificationException() {
        super(
                ErrorCode.CONCURRENT_MODIFICATION,
                "The work order was changed by another request. Refresh it and retry.");
    }
}
