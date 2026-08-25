package com.jon.serviceflow.workorder.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkOrderMutationTest {

    private final WorkOrderTransitionPolicy transitions = new WorkOrderTransitionPolicy();

    @Test
    void updatesEditableDetailsWithoutChangingLifecycleState() {
        Customer original = customer("original");
        Customer replacement = customer("replacement");
        WorkOrder workOrder = new WorkOrder(
                UUID.randomUUID(), original, "Original", null, "1 First St", Set.of(TechnicianSkill.HVAC));

        workOrder.updateDetails(
                replacement,
                "Updated",
                "Updated description",
                "2 Second St",
                Set.of(TechnicianSkill.ELECTRICAL));

        assertThat(workOrder.getCustomer()).isSameAs(replacement);
        assertThat(workOrder.getTitle()).isEqualTo("Updated");
        assertThat(workOrder.getDescription()).isEqualTo("Updated description");
        assertThat(workOrder.getServiceAddress()).isEqualTo("2 Second St");
        assertThat(workOrder.getRequiredSkills()).containsExactly(TechnicianSkill.ELECTRICAL);
        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.NEW);
    }

    @Test
    void cancellationUsesTransitionPolicy() {
        WorkOrder workOrder = unscheduled();

        workOrder.cancel(transitions);

        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.CANCELLED);
        assertThatThrownBy(() -> workOrder.cancel(transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
    }

    @Test
    void startAndCompleteUsePolicyAndCallerSuppliedCompletionTime() {
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");
        OffsetDateTime completion = OffsetDateTime.parse("2026-09-02T11:17:00Z");
        WorkOrder workOrder = scheduled(start);

        workOrder.start(transitions);
        workOrder.complete(transitions, completion);

        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
        assertThat(workOrder.getCompletedAt()).isEqualTo(completion);
        assertThatThrownBy(() -> workOrder.start(transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
    }

    @Test
    void cannotStartAnUnscheduledWorkOrder() {
        assertThatThrownBy(() -> unscheduled().start(transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
    }

    @Test
    void assignmentWithoutScheduleRemainsNew() {
        WorkOrder workOrder = unscheduled();
        Technician technician = technician();

        workOrder.assign(technician, null, null, transitions);

        assertThat(workOrder.getTechnician()).isSameAs(technician);
        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(workOrder.getScheduledStart()).isNull();
    }

    @Test
    void scheduledAssignmentAndRescheduleProduceScheduledState() {
        WorkOrder workOrder = unscheduled();
        Technician technician = technician();
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");

        workOrder.assign(technician, start, start.plusHours(2), transitions);
        workOrder.schedule(start.plusHours(3), start.plusHours(4), transitions);

        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.SCHEDULED);
        assertThat(workOrder.getScheduledStart()).isEqualTo(start.plusHours(3));
        assertThat(workOrder.getScheduledEnd()).isEqualTo(start.plusHours(4));
    }

    @Test
    void unassignmentBeforeStartClearsScheduleAndReturnsToNew() {
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");
        WorkOrder workOrder = scheduled(start);

        workOrder.unassign(transitions);

        assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(workOrder.getTechnician()).isNull();
        assertThat(workOrder.getScheduledStart()).isNull();
        assertThat(workOrder.getScheduledEnd()).isNull();
    }

    @Test
    void inProgressAndTerminalWorkCannotBeAssignedScheduledOrUnassigned() {
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");
        WorkOrder inProgress = scheduled(start);
        inProgress.start(transitions);

        assertThatThrownBy(() -> inProgress.assign(technician(), null, null, transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
        assertThatThrownBy(() -> inProgress.schedule(start.plusHours(3), start.plusHours(4), transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
        assertThatThrownBy(() -> inProgress.unassign(transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);

        WorkOrder cancelled = unscheduled();
        cancelled.cancel(transitions);
        assertThatThrownBy(() -> cancelled.assign(technician(), null, null, transitions))
                .isInstanceOf(InvalidWorkOrderStatusTransitionException.class);
    }

    @Test
    void scheduleRequiresAssignmentAndAnIncreasingCompleteRange() {
        WorkOrder workOrder = unscheduled();
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");

        assertThatThrownBy(() -> workOrder.schedule(start, start.plusHours(1), transitions))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workOrder.assign(technician(), start, null, transitions))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> workOrder.assign(technician(), start, start, transitions))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static WorkOrder unscheduled() {
        return new WorkOrder(
                UUID.randomUUID(),
                customer("new"),
                "New work",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC));
    }

    private static WorkOrder scheduled(OffsetDateTime start) {
        return new WorkOrder(
                UUID.randomUUID(),
                customer("scheduled"),
                technician(),
                "Scheduled work",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC),
                start,
                start.plusHours(2),
                WorkOrderStatus.SCHEDULED,
                null);
    }

    private static Customer customer(String label) {
        UUID id = UUID.randomUUID();
        return new Customer(id, label, "Customer", label + "-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Test",
                "Technician",
                "tech-" + id + "@example.com",
                "907-555-0200",
                Set.of(TechnicianSkill.HVAC));
    }
}
