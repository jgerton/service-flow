package com.jon.serviceflow.workorder.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.domain.WorkOrderTransitionPolicy;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class WorkOrderSchedulingRepositoryIT extends PostgreSQLIntegrationTest {

    static final String CONSTRAINT_NAME = "work_orders_technician_schedule_excl";
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-09-02T17:00:00Z");

    @Autowired private WorkOrderRepository workOrders;

    @Autowired private CustomerRepository customers;

    @Autowired private TechnicianRepository technicians;

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void cleanTables() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
    }

    @Test
    void conflictQueryUsesHalfOpenIntersectionAndExcludesCurrentWorkOrder() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        WorkOrder existing = workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, technician, START));

        assertConflict(existing, technician, START, START.plusHours(2));
        assertConflict(existing, technician, START.plusMinutes(30), START.plusHours(1));
        assertConflict(existing, technician, START.minusHours(1), START.plusHours(3));
        assertConflict(existing, technician, START.minusHours(1), START.plusHours(1));
        assertConflict(existing, technician, START.plusHours(1), START.plusHours(3));

        assertThat(conflicts(technician, START.minusHours(2), START, null)).isEmpty();
        assertThat(conflicts(technician, START.plusHours(2), START.plusHours(3), null)).isEmpty();
        assertThat(conflicts(technician, START, START.plusHours(2), existing.getId())).isEmpty();
    }

    @Test
    void conflictQueryIgnoresCancelledAndOtherTechnicians() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        Technician otherTechnician = technicians.saveAndFlush(technician());
        WorkOrder cancelled = WorkOrderTestFixture.scheduled(customer, technician, START);
        cancelled.cancel(new WorkOrderTransitionPolicy());
        workOrders.saveAndFlush(cancelled);
        workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, otherTechnician, START));

        assertThat(conflicts(technician, START, START.plusHours(2), null)).isEmpty();
    }

    @Test
    void exclusionConstraintAllowsAdjacencyAndCancellationButRejectsOverlapWithStableName() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, technician, START));
        workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, technician, START.plusHours(2)));

        WorkOrder cancelledOverlap = WorkOrderTestFixture.scheduled(customer, technician, START.plusMinutes(30));
        cancelledOverlap.cancel(new WorkOrderTransitionPolicy());
        workOrders.saveAndFlush(cancelledOverlap);

        assertThatThrownBy(() -> workOrders.saveAndFlush(
                        WorkOrderTestFixture.scheduled(customer, technician, START.plusHours(1))))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(exception -> assertThat(constraintName(exception)).isEqualTo(CONSTRAINT_NAME));
    }

    @Test
    void migrationInstallsBtreeGistAndNamedExclusionConstraint() {
        assertThat(jdbc.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'btree_gist')", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForObject(
                        "SELECT contype FROM pg_constraint WHERE conname = ?", String.class, CONSTRAINT_NAME))
                .isEqualTo("x");
    }

    private void assertConflict(
            WorkOrder expected,
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end) {
        assertThat(conflicts(technician, start, end, null))
                .extracting(WorkOrder::getId)
                .containsExactly(expected.getId());
    }

    private java.util.List<WorkOrder> conflicts(
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end,
            UUID excludedWorkOrderId) {
        return workOrders.findSchedulingConflicts(technician.getId(), start, end, excludedWorkOrderId);
    }

    private static String constraintName(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof PSQLException postgres && postgres.getServerErrorMessage() != null) {
                return postgres.getServerErrorMessage().getConstraint();
            }
            current = current.getCause();
        }
        return null;
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Schedule", "Customer", "customer-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Schedule",
                "Technician",
                "technician-" + id + "@example.com",
                "907-555-0199",
                Set.of(TechnicianSkill.HVAC));
    }
}
