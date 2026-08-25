package com.jon.serviceflow.workorder.application;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@FunctionalInterface
public interface WorkOrderScheduleConflictChecker {

    Optional<UUID> findConflict(
            UUID technicianId,
            OffsetDateTime start,
            OffsetDateTime end,
            UUID excludedWorkOrderId);
}
