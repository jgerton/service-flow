package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.api.WorkOrderAssignRequest;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTransitionPolicy;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class WorkOrderConstraintTranslationTest {

    private static final String EXCLUSION_CONSTRAINT = "work_orders_technician_schedule_excl";

    @Test
    void translatesOnlyTheSchedulingExclusionConstraint() {
        WorkOrderRepository workOrders = mock(WorkOrderRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        TechnicianRepository technicians = mock(TechnicianRepository.class);
        WorkOrderScheduleConflictChecker conflicts = mock(WorkOrderScheduleConflictChecker.class);
        WorkOrderService service = new WorkOrderService(
                workOrders,
                customers,
                technicians,
                new WorkOrderMapper(),
                new WorkOrderTransitionPolicy(),
                Clock.systemUTC(),
                conflicts,
                null);

        Customer customer = new Customer(
                UUID.randomUUID(), "Test", "Customer", "constraint@example.com", "907-555-0100");
        Technician technician = new Technician(
                UUID.randomUUID(),
                "Test",
                "Technician",
                "constraint-tech@example.com",
                "907-555-0101",
                Set.of(TechnicianSkill.HVAC));
        WorkOrder workOrder = new WorkOrder(
                UUID.randomUUID(), customer, "Repair", null, "1 Test St", Set.of(TechnicianSkill.HVAC));
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T17:00:00Z");

        when(workOrders.findById(workOrder.getId())).thenReturn(Optional.of(workOrder));
        when(technicians.findById(technician.getId())).thenReturn(Optional.of(technician));
        doThrow(integrityFailure(EXCLUSION_CONSTRAINT))
                .when(workOrders)
                .saveAndFlush(workOrder);

        assertThatThrownBy(() -> service.assign(
                        workOrder.getId(),
                        new WorkOrderAssignRequest(technician.getId(), start, start.plusHours(2))))
                .isInstanceOfSatisfying(WorkOrderSchedulingConflictException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT));

        doThrow(integrityFailure("some_other_constraint"))
                .when(workOrders)
                .saveAndFlush(workOrder);
        assertThatThrownBy(() -> service.assign(
                        workOrder.getId(),
                        new WorkOrderAssignRequest(technician.getId(), start, start.plusHours(2))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static DataIntegrityViolationException integrityFailure(String constraintName) {
        var hibernateFailure = new ConstraintViolationException(
                "constraint violation",
                new SQLException("constraint violation"),
                "update work_orders",
                constraintName);
        return new DataIntegrityViolationException("write failed", hibernateFailure);
    }
}
