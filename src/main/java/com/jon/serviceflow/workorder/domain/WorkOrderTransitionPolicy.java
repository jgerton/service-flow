package com.jon.serviceflow.workorder.domain;

import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Defines the complete work-order lifecycle independently of transport and persistence concerns. */
@Component
public final class WorkOrderTransitionPolicy {

    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> ALLOWED_TRANSITIONS = transitions();

    public boolean isAllowed(WorkOrderStatus current, WorkOrderStatus target) {
        Objects.requireNonNull(current, "current status is required");
        Objects.requireNonNull(target, "target status is required");
        return ALLOWED_TRANSITIONS.get(current).contains(target);
    }

    public void requireAllowed(WorkOrderStatus current, WorkOrderStatus target) {
        if (!isAllowed(current, target)) {
            throw new InvalidWorkOrderStatusTransitionException(current, target);
        }
    }

    public Set<WorkOrderStatus> allowedTargets(WorkOrderStatus current) {
        Objects.requireNonNull(current, "current status is required");
        return ALLOWED_TRANSITIONS.get(current);
    }

    private static Map<WorkOrderStatus, Set<WorkOrderStatus>> transitions() {
        EnumMap<WorkOrderStatus, Set<WorkOrderStatus>> transitions = new EnumMap<>(WorkOrderStatus.class);
        transitions.put(WorkOrderStatus.NEW, Set.of(WorkOrderStatus.SCHEDULED, WorkOrderStatus.CANCELLED));
        transitions.put(
                WorkOrderStatus.SCHEDULED,
                Set.of(WorkOrderStatus.NEW, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CANCELLED));
        transitions.put(WorkOrderStatus.IN_PROGRESS, Set.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.CANCELLED));
        transitions.put(WorkOrderStatus.COMPLETED, Set.of());
        transitions.put(WorkOrderStatus.CANCELLED, Set.of());
        return Map.copyOf(transitions);
    }
}
