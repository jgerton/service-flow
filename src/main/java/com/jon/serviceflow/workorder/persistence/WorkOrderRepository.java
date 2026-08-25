package com.jon.serviceflow.workorder.persistence;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkOrderRepository
        extends JpaRepository<WorkOrder, UUID>, JpaSpecificationExecutor<WorkOrder> {

    boolean existsByIdAndTechnician_Id(UUID id, UUID technicianId);

    @Override
    @EntityGraph(attributePaths = {"customer", "technician"})
    Page<WorkOrder> findAll(Specification<WorkOrder> specification, Pageable pageable);

    @Query("select distinct workOrder from WorkOrder workOrder "
            + "join workOrder.requiredSkills skill where skill = :skill")
    List<WorkOrder> findAllRequiringSkill(@Param("skill") TechnicianSkill skill);

    @Query("""
            select workOrder from WorkOrder workOrder
            where workOrder.technician.id = :technicianId
              and workOrder.status <> com.jon.serviceflow.workorder.WorkOrderStatus.CANCELLED
              and workOrder.scheduledStart < :scheduledEnd
              and workOrder.scheduledEnd > :scheduledStart
              and (:excludedWorkOrderId is null or workOrder.id <> :excludedWorkOrderId)
            order by workOrder.scheduledStart, workOrder.id
            """)
    List<WorkOrder> findSchedulingConflicts(
            @Param("technicianId") UUID technicianId,
            @Param("scheduledStart") OffsetDateTime scheduledStart,
            @Param("scheduledEnd") OffsetDateTime scheduledEnd,
            @Param("excludedWorkOrderId") UUID excludedWorkOrderId);
}
