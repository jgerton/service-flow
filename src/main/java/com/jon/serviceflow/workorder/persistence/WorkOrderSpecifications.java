package com.jon.serviceflow.workorder.persistence;

import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class WorkOrderSpecifications {

    private WorkOrderSpecifications() {}

    public static Specification<WorkOrder> hasStatus(WorkOrderStatus status) {
        return status == null
                ? Specification.unrestricted()
                : (root, query, builder) -> builder.equal(root.get("status"), status);
    }

    public static Specification<WorkOrder> hasCustomer(UUID customerId) {
        return customerId == null
                ? Specification.unrestricted()
                : (root, query, builder) -> builder.equal(root.get("customer").get("id"), customerId);
    }

    public static Specification<WorkOrder> hasTechnician(UUID technicianId) {
        return technicianId == null
                ? Specification.unrestricted()
                : (root, query, builder) -> builder.equal(root.get("technician").get("id"), technicianId);
    }

    public static Specification<WorkOrder> hasAssignmentState(Boolean unassigned) {
        if (unassigned == null) {
            return Specification.unrestricted();
        }
        return unassigned
                ? (root, query, builder) -> builder.isNull(root.get("technician"))
                : (root, query, builder) -> builder.isNotNull(root.get("technician"));
    }

    /** Selects schedules intersecting the half-open window {@code [from, to)}. */
    public static Specification<WorkOrder> intersects(OffsetDateTime from, OffsetDateTime to) {
        if (from == null && to == null) {
            return Specification.unrestricted();
        }
        return (root, query, builder) -> {
            if (from != null && to != null) {
                return builder.and(
                        builder.greaterThan(root.get("scheduledEnd"), from),
                        builder.lessThan(root.get("scheduledStart"), to));
            }
            return from != null
                    ? builder.greaterThan(root.get("scheduledEnd"), from)
                    : builder.lessThan(root.get("scheduledStart"), to);
        };
    }
}
