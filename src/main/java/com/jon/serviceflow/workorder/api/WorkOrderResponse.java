package com.jon.serviceflow.workorder.api;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

public record WorkOrderResponse(
        UUID id,
        UUID customerId,
        UUID technicianId,
        String title,
        String description,
        String serviceAddress,
        Set<TechnicianSkill> requiredSkills,
        OffsetDateTime scheduledStart,
        OffsetDateTime scheduledEnd,
        WorkOrderStatus status,
        OffsetDateTime completedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        long version) {

    public WorkOrderResponse {
        requiredSkills = Set.copyOf(requiredSkills);
    }
}
