package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import java.util.Map;
import java.util.UUID;

public final class WorkOrderSchedulingConflictException extends ApiException {

    public WorkOrderSchedulingConflictException() {
        super(
                ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT,
                "The technician is already assigned during the requested time.");
    }

    public WorkOrderSchedulingConflictException(UUID conflictingWorkOrderId) {
        super(
                ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT,
                "The technician is already assigned during the requested time.",
                Map.of("conflictingWorkOrderId", conflictingWorkOrderId));
    }
}
