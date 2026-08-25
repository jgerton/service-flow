package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;

public final class WorkOrderTechnicianSkillMismatchException extends ApiException {

    public WorkOrderTechnicianSkillMismatchException() {
        super(ErrorCode.TECHNICIAN_SKILL_MISMATCH, "The technician lacks one or more required skills.");
    }
}
