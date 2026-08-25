package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class RepositoryWorkOrderScheduleConflictChecker implements WorkOrderScheduleConflictChecker {

    private final WorkOrderRepository repository;

    public RepositoryWorkOrderScheduleConflictChecker(WorkOrderRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<UUID> findConflict(
            UUID technicianId, OffsetDateTime start, OffsetDateTime end, UUID excludedWorkOrderId) {
        return repository.findSchedulingConflicts(technicianId, start, end, excludedWorkOrderId)
                .stream()
                .findFirst()
                .map(workOrder -> workOrder.getId());
    }
}
