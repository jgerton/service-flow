package com.jon.serviceflow.workorder.api;

import com.jon.serviceflow.common.api.DtoMapper;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import org.springframework.stereotype.Component;

@Component
public class WorkOrderMapper implements DtoMapper<WorkOrder, WorkOrderResponse> {

    @Override
    public WorkOrderResponse toDto(WorkOrder workOrder) {
        return new WorkOrderResponse(
                workOrder.getId(),
                workOrder.getCustomer().getId(),
                workOrder.getTechnician() == null ? null : workOrder.getTechnician().getId(),
                workOrder.getTitle(),
                workOrder.getDescription(),
                workOrder.getServiceAddress(),
                workOrder.getRequiredSkills(),
                workOrder.getScheduledStart(),
                workOrder.getScheduledEnd(),
                workOrder.getStatus(),
                workOrder.getCompletedAt(),
                workOrder.getCreatedAt(),
                workOrder.getUpdatedAt(),
                workOrder.getVersion());
    }
}
