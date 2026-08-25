package com.jon.serviceflow.workorder.domain;

import static com.jon.serviceflow.technician.domain.TechnicianSkill.HVAC;
import static com.jon.serviceflow.workorder.WorkOrderStatus.CANCELLED;
import static com.jon.serviceflow.workorder.WorkOrderStatus.COMPLETED;
import static com.jon.serviceflow.workorder.WorkOrderStatus.IN_PROGRESS;
import static com.jon.serviceflow.workorder.WorkOrderStatus.NEW;
import static com.jon.serviceflow.workorder.WorkOrderStatus.SCHEDULED;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkOrderInvariantTest {

    private static final OffsetDateTime START = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

    @Test
    void requiresAtLeastOneRequiredSkillOnCreationAndUpdate() {
        assertThatThrownBy(() -> new WorkOrder(
                        UUID.randomUUID(), customer(), "Title", null, "Address", Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one required skill");

        WorkOrder workOrder = minimal();
        assertThatThrownBy(() -> workOrder.updateDetails(customer(), "Changed", null, "Address", Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one required skill");
    }

    @Test
    void newMayBeAssignedButCannotBeScheduled() {
        assertThatCode(() -> state(technician(), null, null, NEW, null)).doesNotThrowAnyException();
        assertInvalid(technician(), START, START.plusHours(1), NEW, null, "new work order");
    }

    @Test
    void scheduleMustBePairedIncreasingAndAssigned() {
        assertInvalid(technician(), START, null, CANCELLED, null, "both be provided");
        assertInvalid(technician(), START, START, CANCELLED, null, "after scheduled start");
        assertInvalid(null, START, START.plusHours(1), CANCELLED, null, "requires a technician");
    }

    @Test
    void activeStatusesRequireAssignmentAndSchedule() {
        for (WorkOrderStatus status : Set.of(SCHEDULED, IN_PROGRESS, COMPLETED)) {
            OffsetDateTime completedAt = status == COMPLETED ? START.plusHours(1) : null;
            assertInvalid(null, null, null, status, completedAt, "active lifecycle status");
            assertThatCode(() -> state(
                            technician(), START, START.plusHours(1), status, completedAt))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void completedAtExistsIfAndOnlyIfCompletedWhileCancelledMayRetainHistory() {
        assertInvalid(technician(), START, START.plusHours(1), COMPLETED, null, "if and only if");
        assertInvalid(null, null, null, CANCELLED, START, "if and only if");
        assertThatCode(() -> state(
                        technician(), START, START.plusHours(1), CANCELLED, null))
                .doesNotThrowAnyException();
        assertThatCode(() -> state(null, null, null, CANCELLED, null)).doesNotThrowAnyException();
    }

    private static WorkOrder minimal() {
        return new WorkOrder(UUID.randomUUID(), customer(), "Title", null, "Address", Set.of(HVAC));
    }

    private static WorkOrder state(
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end,
            WorkOrderStatus status,
            OffsetDateTime completedAt) {
        return new WorkOrder(
                UUID.randomUUID(),
                customer(),
                technician,
                "Title",
                null,
                "Address",
                Set.of(HVAC),
                start,
                end,
                status,
                completedAt);
    }

    private static void assertInvalid(
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end,
            WorkOrderStatus status,
            OffsetDateTime completedAt,
            String message) {
        assertThatThrownBy(() -> state(technician, start, end, status, completedAt))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(message);
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Work", "Customer", "customer-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Field",
                "Technician",
                "technician-" + id + "@example.com",
                "907-555-0199",
                Set.<TechnicianSkill>of(HVAC));
    }
}
