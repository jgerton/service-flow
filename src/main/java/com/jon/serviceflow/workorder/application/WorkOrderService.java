package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.common.persistence.DatabaseConstraint;
import com.jon.serviceflow.auth.application.ServiceFlowAuthorization;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.api.WorkOrderAssignRequest;
import com.jon.serviceflow.workorder.api.WorkOrderCreateRequest;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.api.WorkOrderScheduleRequest;
import com.jon.serviceflow.workorder.api.WorkOrderUpdateRequest;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTransitionPolicy;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class WorkOrderService {

    private static final String SCHEDULE_EXCLUSION_CONSTRAINT =
            "work_orders_technician_schedule_excl";

    private final WorkOrderRepository workOrders;
    private final CustomerRepository customers;
    private final TechnicianRepository technicians;
    private final WorkOrderMapper mapper;
    private final WorkOrderTransitionPolicy transitions;
    private final Clock clock;
    private final WorkOrderScheduleConflictChecker conflictChecker;
    private final ServiceFlowAuthorization authorization;

    public WorkOrderService(
            WorkOrderRepository workOrders,
            CustomerRepository customers,
            TechnicianRepository technicians,
            WorkOrderMapper mapper,
            WorkOrderTransitionPolicy transitions,
            Clock clock,
            WorkOrderScheduleConflictChecker conflictChecker,
            ServiceFlowAuthorization authorization) {
        this.workOrders = workOrders;
        this.customers = customers;
        this.technicians = technicians;
        this.mapper = mapper;
        this.transitions = transitions;
        this.clock = clock;
        this.conflictChecker = conflictChecker;
        this.authorization = authorization;
    }

    @Transactional
    public WorkOrderResponse create(WorkOrderCreateRequest request) {
        Customer customer = requireActiveCustomer(request.customerId());
        WorkOrder workOrder = new WorkOrder(
                UUID.randomUUID(),
                customer,
                request.title(),
                request.description(),
                request.serviceAddress(),
                request.requiredSkills());
        if (request.technicianId() != null) {
            Technician technician = requireAssignableTechnician(request.technicianId(), workOrder);
            requireScheduleAvailable(
                    workOrder.getId(), technician.getId(), request.scheduledStart(), request.scheduledEnd());
            workOrder.assign(technician, request.scheduledStart(), request.scheduledEnd(), transitions);
        } else if (request.scheduledStart() != null || request.scheduledEnd() != null) {
            throw invalidAssignment("A technician is required when creating a scheduled work order.");
        }
        return mapper.toDto(saveAndFlush(workOrder));
    }

    public WorkOrderResponse get(UUID id) {
        WorkOrder workOrder = requireWorkOrder(id);
        authorization.requireCurrentWorkOrderAccess(workOrder);
        return mapper.toDto(workOrder);
    }

    @Transactional
    public WorkOrderResponse update(UUID id, WorkOrderUpdateRequest request) {
        WorkOrder workOrder = requireWorkOrder(id);
        requireMutable(workOrder);
        requireCurrentVersion(workOrder, request.version());
        requireAssignedTechnicianQualified(workOrder, request.requiredSkills());
        Customer customer = requireActiveCustomer(request.customerId());
        workOrder.updateDetails(
                customer,
                request.title(),
                request.description(),
                request.serviceAddress(),
                request.requiredSkills());
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse cancel(UUID id) {
        WorkOrder workOrder = requireWorkOrder(id);
        workOrder.cancel(transitions);
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse start(UUID id) {
        WorkOrder workOrder = requireWorkOrder(id);
        authorization.requireCurrentWorkOrderAccess(workOrder);
        workOrder.start(transitions);
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse complete(UUID id) {
        WorkOrder workOrder = requireWorkOrder(id);
        authorization.requireCurrentWorkOrderAccess(workOrder);
        workOrder.complete(transitions, OffsetDateTime.now(clock));
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse assign(UUID id, WorkOrderAssignRequest request) {
        WorkOrder workOrder = requireWorkOrder(id);
        Technician technician = requireAssignableTechnician(request.technicianId(), workOrder);
        requireScheduleAvailable(id, technician.getId(), request.scheduledStart(), request.scheduledEnd());
        workOrder.assign(technician, request.scheduledStart(), request.scheduledEnd(), transitions);
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse unassign(UUID id) {
        WorkOrder workOrder = requireWorkOrder(id);
        workOrder.unassign(transitions);
        return mapper.toDto(saveAndFlush(workOrder));
    }

    @Transactional
    public WorkOrderResponse schedule(UUID id, WorkOrderScheduleRequest request) {
        WorkOrder workOrder = requireWorkOrder(id);
        Technician technician = workOrder.getTechnician();
        if (technician == null) {
            throw invalidAssignment("A technician must be assigned before scheduling a work order.");
        }
        requireAssignableTechnician(technician, workOrder);
        requireScheduleAvailable(id, technician.getId(), request.scheduledStart(), request.scheduledEnd());
        workOrder.schedule(request.scheduledStart(), request.scheduledEnd(), transitions);
        return mapper.toDto(saveAndFlush(workOrder));
    }

    private WorkOrder requireWorkOrder(UUID id) {
        return workOrders.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Work order", id));
    }

    private Customer requireActiveCustomer(UUID id) {
        Customer customer = customers.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", id));
        if (!customer.isActive()) {
            throw new InactiveWorkOrderCustomerException();
        }
        return customer;
    }

    private Technician requireAssignableTechnician(UUID id, WorkOrder workOrder) {
        Technician technician = technicians.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Technician", id));
        requireAssignableTechnician(technician, workOrder);
        return technician;
    }

    private static void requireAssignableTechnician(Technician technician, WorkOrder workOrder) {
        if (!technician.isActive()) {
            throw new InactiveWorkOrderTechnicianException();
        }
        requireTechnicianQualified(technician, workOrder.getRequiredSkills());
    }

    private static void requireAssignedTechnicianQualified(
            WorkOrder workOrder, Set<TechnicianSkill> requiredSkills) {
        if (workOrder.getTechnician() != null) {
            requireTechnicianQualified(workOrder.getTechnician(), requiredSkills);
        }
    }

    private static void requireTechnicianQualified(
            Technician technician, Set<TechnicianSkill> requiredSkills) {
        if (!technician.getSkills().containsAll(requiredSkills)) {
            throw new WorkOrderTechnicianSkillMismatchException();
        }
    }

    private void requireScheduleAvailable(
            UUID workOrderId,
            UUID technicianId,
            OffsetDateTime start,
            OffsetDateTime end) {
        if (start != null && end != null) {
            conflictChecker.findConflict(technicianId, start, end, workOrderId)
                    .ifPresent(conflictingId -> {
                        throw new WorkOrderSchedulingConflictException(conflictingId);
                    });
        }
    }

    private WorkOrder saveAndFlush(WorkOrder workOrder) {
        try {
            return workOrders.saveAndFlush(workOrder);
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw new ConcurrentWorkOrderModificationException();
        } catch (DataIntegrityViolationException exception) {
            if (DatabaseConstraint.isNamed(exception, SCHEDULE_EXCLUSION_CONSTRAINT)) {
                throw new WorkOrderSchedulingConflictException();
            }
            throw exception;
        }
    }

    private static void requireCurrentVersion(WorkOrder workOrder, long expectedVersion) {
        if (workOrder.getVersion() != expectedVersion) {
            throw new ConcurrentWorkOrderModificationException();
        }
    }

    private static void requireMutable(WorkOrder workOrder) {
        if (workOrder.getStatus() == WorkOrderStatus.COMPLETED
                || workOrder.getStatus() == WorkOrderStatus.CANCELLED) {
            throw new ApiException(
                    ErrorCode.INVALID_STATUS_TRANSITION,
                    "Completed or cancelled work orders cannot be updated.");
        }
    }

    private static ApiException invalidAssignment(String detail) {
        return new ApiException(ErrorCode.INVALID_STATUS_TRANSITION, detail);
    }
}
