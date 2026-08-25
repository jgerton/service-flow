package com.jon.serviceflow.workorder.domain;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.workorder.WorkOrderStatus;

public final class InvalidWorkOrderStatusTransitionException extends ApiException {

    public InvalidWorkOrderStatusTransitionException(WorkOrderStatus current, WorkOrderStatus target) {
        super(
                ErrorCode.INVALID_STATUS_TRANSITION,
                "Work order status cannot transition from " + current + " to " + target + ".");
    }
}
