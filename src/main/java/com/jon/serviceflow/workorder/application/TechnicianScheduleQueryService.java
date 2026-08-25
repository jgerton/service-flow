package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TechnicianScheduleQueryService {

    private final TechnicianRepository technicians;
    private final EntityManager entityManager;
    private final WorkOrderMapper mapper;

    public TechnicianScheduleQueryService(
            TechnicianRepository technicians, EntityManager entityManager, WorkOrderMapper mapper) {
        this.technicians = technicians;
        this.entityManager = entityManager;
        this.mapper = mapper;
    }

    public List<WorkOrderResponse> getSchedule(UUID technicianId, String from, String to) {
        OffsetDateTime parsedFrom = WorkOrderQueryService.parseDateTime("from", from);
        OffsetDateTime parsedTo = WorkOrderQueryService.parseDateTime("to", to);
        if (parsedFrom == null) {
            throw new InvalidPageRequestException("from", "is required");
        }
        if (parsedTo == null) {
            throw new InvalidPageRequestException("to", "is required");
        }
        WorkOrderQueryService.validateWindow(parsedFrom, parsedTo);
        if (!technicians.existsById(technicianId)) {
            throw new ResourceNotFoundException("Technician", technicianId);
        }

        return entityManager.createQuery(
                        """
                        select workOrder from WorkOrder workOrder
                        join fetch workOrder.customer
                        join fetch workOrder.technician
                        where workOrder.technician.id = :technicianId
                          and workOrder.scheduledStart < :to
                          and workOrder.scheduledEnd > :from
                        order by workOrder.scheduledStart asc, workOrder.id asc
                        """,
                        WorkOrder.class)
                .setParameter("technicianId", technicianId)
                .setParameter("from", parsedFrom)
                .setParameter("to", parsedTo)
                .getResultList()
                .stream()
                .map(mapper::toDto)
                .toList();
    }
}
