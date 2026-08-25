package com.jon.serviceflow.reporting.application;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.reporting.api.OperationsSummaryResponse;
import com.jon.serviceflow.reporting.api.TechnicianWorkloadResponse;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OperationsSummaryQueryService {

    private final EntityManager entityManager;

    public OperationsSummaryQueryService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public OperationsSummaryResponse getSummary(String from, String to) {
        OffsetDateTime parsedFrom = parseRequiredDateTime("from", from);
        OffsetDateTime parsedTo = parseRequiredDateTime("to", to);
        if (!parsedTo.isAfter(parsedFrom)) {
            throw new InvalidPageRequestException("to", "must be after from");
        }

        return new OperationsSummaryResponse(
                parsedFrom,
                parsedTo,
                countScheduleIntersection(WorkOrderStatus.SCHEDULED, parsedFrom, parsedTo),
                countUnassignedBefore(parsedTo),
                countScheduleIntersection(WorkOrderStatus.IN_PROGRESS, parsedFrom, parsedTo),
                countCompletions(parsedFrom, parsedTo),
                countScheduleIntersection(WorkOrderStatus.CANCELLED, parsedFrom, parsedTo),
                technicianWorkloads(parsedFrom, parsedTo));
    }

    private long countScheduleIntersection(
            WorkOrderStatus status, OffsetDateTime from, OffsetDateTime to) {
        return entityManager.createQuery(
                        """
                        select count(workOrder.id) from WorkOrder workOrder
                        where workOrder.status = :status
                          and workOrder.scheduledStart < :to
                          and workOrder.scheduledEnd > :from
                        """,
                        Long.class)
                .setParameter("status", status)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    private long countUnassignedBefore(OffsetDateTime to) {
        return entityManager.createQuery(
                        """
                        select count(workOrder.id) from WorkOrder workOrder
                        where workOrder.status = :status
                          and workOrder.technician is null
                          and workOrder.createdAt < :to
                        """,
                        Long.class)
                .setParameter("status", WorkOrderStatus.NEW)
                .setParameter("to", to)
                .getSingleResult();
    }

    private long countCompletions(OffsetDateTime from, OffsetDateTime to) {
        return entityManager.createQuery(
                        """
                        select count(workOrder.id) from WorkOrder workOrder
                        where workOrder.status = :status
                          and workOrder.completedAt >= :from
                          and workOrder.completedAt < :to
                        """,
                        Long.class)
                .setParameter("status", WorkOrderStatus.COMPLETED)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    private List<TechnicianWorkloadResponse> technicianWorkloads(
            OffsetDateTime from, OffsetDateTime to) {
        return entityManager.createQuery(
                        """
                        select new com.jon.serviceflow.reporting.api.TechnicianWorkloadResponse(
                            technician.id,
                            concat(concat(technician.firstName, ' '), technician.lastName),
                            count(workOrder.id))
                        from WorkOrder workOrder
                        join workOrder.technician technician
                        where workOrder.status <> :cancelled
                          and workOrder.scheduledStart < :to
                          and workOrder.scheduledEnd > :from
                        group by technician.id, technician.firstName, technician.lastName
                        order by technician.lastName asc, technician.firstName asc, technician.id asc
                        """,
                        TechnicianWorkloadResponse.class)
                .setParameter("cancelled", WorkOrderStatus.CANCELLED)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
    }

    private static OffsetDateTime parseRequiredDateTime(String field, String value) {
        if (value == null) {
            throw new InvalidPageRequestException(field, "is required");
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new InvalidPageRequestException(field, "must be an ISO-8601 date-time with an offset");
        }
    }
}
