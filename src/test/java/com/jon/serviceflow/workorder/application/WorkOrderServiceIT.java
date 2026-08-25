package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.api.WorkOrderCreateRequest;
import com.jon.serviceflow.workorder.api.WorkOrderAssignRequest;
import com.jon.serviceflow.workorder.api.WorkOrderScheduleRequest;
import com.jon.serviceflow.workorder.api.WorkOrderUpdateRequest;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

@Import(WorkOrderServiceIT.FixedClockConfiguration.class)
class WorkOrderServiceIT extends PostgreSQLIntegrationTest {

    private static final Instant COMPLETION_INSTANT = Instant.parse("2026-09-02T19:17:00Z");

    @Autowired private WorkOrderService service;

    @Autowired private WorkOrderRepository workOrders;

    @Autowired private CustomerRepository customers;

    @Autowired private TechnicianRepository technicians;

    @BeforeEach
    void cleanTables() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
    }

    @Test
    void createsGetsAndVersionUpdatesAnUnassignedWorkOrder() {
        Customer customer = customers.saveAndFlush(customer(true));
        var created = service.create(createRequest(customer.getId()));

        assertThat(created.status()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(created.customerId()).isEqualTo(customer.getId());
        assertThat(created.technicianId()).isNull();
        assertThat(service.get(created.id())).isEqualTo(created);

        Customer replacement = customers.saveAndFlush(customer(true));
        var updated = service.update(
                created.id(),
                new WorkOrderUpdateRequest(
                        replacement.getId(),
                        "Updated title",
                        "Updated description",
                        "200 Updated Ave, Anchorage, AK 99501",
                        Set.of(TechnicianSkill.ELECTRICAL),
                        created.version()));

        assertThat(updated.customerId()).isEqualTo(replacement.getId());
        assertThat(updated.title()).isEqualTo("Updated title");
        assertThat(updated.requiredSkills()).containsExactly(TechnicianSkill.ELECTRICAL);
        assertThat(updated.version()).isGreaterThan(created.version());
    }

    @Test
    void requiredSkillMismatchLeavesAssignedWorkOrderUnchangedEvenWhenTechnicianIsInactive() {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        var created = service.create(new WorkOrderCreateRequest(
                customer.getId(),
                "Original title",
                "Original description",
                "1 Original St",
                Set.of(TechnicianSkill.HVAC),
                technician.getId(),
                null,
                null));
        technician.deactivate();
        technicians.saveAndFlush(technician);

        var descriptiveUpdate = service.update(
                created.id(),
                new WorkOrderUpdateRequest(
                        customer.getId(),
                        "Allowed inactive-tech update",
                        "Still HVAC",
                        "2 Updated St",
                        Set.of(TechnicianSkill.HVAC),
                        created.version()));
        Customer replacement = customers.saveAndFlush(customer(true));

        assertThatThrownBy(() -> service.update(
                        created.id(),
                        new WorkOrderUpdateRequest(
                                replacement.getId(),
                                "Must not leak",
                                "Must not leak",
                                "3 Rejected St",
                                Set.of(TechnicianSkill.PLUMBING),
                                descriptiveUpdate.version())))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(ErrorCode.TECHNICIAN_SKILL_MISMATCH));

        var unchanged = service.get(created.id());
        assertThat(unchanged.customerId()).isEqualTo(customer.getId());
        assertThat(unchanged.title()).isEqualTo("Allowed inactive-tech update");
        assertThat(unchanged.description()).isEqualTo("Still HVAC");
        assertThat(unchanged.serviceAddress()).isEqualTo("2 Updated St");
        assertThat(unchanged.requiredSkills()).containsExactly(TechnicianSkill.HVAC);
        assertThat(unchanged.version()).isEqualTo(descriptiveUpdate.version());
    }

    @Test
    void rejectsMissingAndInactiveCustomers() {
        UUID missingCustomer = UUID.randomUUID();
        assertThatThrownBy(() -> service.create(createRequest(missingCustomer)))
                .isInstanceOf(ResourceNotFoundException.class);

        Customer inactive = customers.saveAndFlush(customer(false));
        assertThatThrownBy(() -> service.create(createRequest(inactive.getId())))
                .isInstanceOf(InactiveWorkOrderCustomerException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).errorCode())
                        .isEqualTo(ErrorCode.CUSTOMER_INACTIVE));
    }

    @Test
    void createsWithAnInitialAssignmentWithoutScheduling() {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        WorkOrderCreateRequest request = new WorkOrderCreateRequest(
                customer.getId(),
                "Assigned early",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC),
                technician.getId(),
                null,
                null);

        var created = service.create(request);

        assertThat(created.technicianId()).isEqualTo(technician.getId());
        assertThat(created.status()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(created.scheduledStart()).isNull();
    }

    @Test
    void createsWithInitialScheduledAssignment() {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");

        var created = service.create(new WorkOrderCreateRequest(
                customer.getId(),
                "Scheduled initially",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC),
                technician.getId(),
                start,
                start.plusHours(2)));

        assertThat(created.status()).isEqualTo(WorkOrderStatus.SCHEDULED);
        assertThat(created.technicianId()).isEqualTo(technician.getId());
        assertThat(created.scheduledStart()).isEqualTo(start);
    }

    @Test
    void assignmentRequiresExistingActiveTechnicianWithEverySkill() {
        Customer customer = customers.saveAndFlush(customer(true));
        var workOrder = service.create(createRequest(customer.getId()));

        assertThatThrownBy(() -> service.assign(
                        workOrder.id(), new WorkOrderAssignRequest(UUID.randomUUID(), null, null)))
                .isInstanceOf(ResourceNotFoundException.class);

        Technician inactive = technician();
        inactive.deactivate();
        technicians.saveAndFlush(inactive);
        assertThatThrownBy(() -> service.assign(
                        workOrder.id(), new WorkOrderAssignRequest(inactive.getId(), null, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(ErrorCode.TECHNICIAN_INACTIVE));

        Technician mismatch = technicians.saveAndFlush(technician());
        assertThatThrownBy(() -> service.assign(
                        workOrder.id(), new WorkOrderAssignRequest(mismatch.getId(), null, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(ErrorCode.TECHNICIAN_SKILL_MISMATCH));
    }

    @Test
    void assignScheduleRescheduleAndUnassignFollowPreStartLifecycle() {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        var workOrder = service.create(new WorkOrderCreateRequest(
                customer.getId(),
                "HVAC work",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC),
                null,
                null,
                null));
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");

        var assigned = service.assign(
                workOrder.id(), new WorkOrderAssignRequest(technician.getId(), null, null));
        var scheduled = service.schedule(
                workOrder.id(), new WorkOrderScheduleRequest(start, start.plusHours(2)));
        var rescheduled = service.schedule(
                workOrder.id(), new WorkOrderScheduleRequest(start.plusHours(3), start.plusHours(4)));
        var unassigned = service.unassign(workOrder.id());

        assertThat(assigned.status()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(scheduled.status()).isEqualTo(WorkOrderStatus.SCHEDULED);
        assertThat(rescheduled.scheduledStart()).isEqualTo(start.plusHours(3));
        assertThat(unassigned.status()).isEqualTo(WorkOrderStatus.NEW);
        assertThat(unassigned.technicianId()).isNull();
        assertThat(unassigned.scheduledStart()).isNull();
    }

    @Test
    void schedulingPrecheckRejectsOverlapButAllowsAdjacentInterval() {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");
        var existing = service.create(new WorkOrderCreateRequest(
                customer.getId(),
                "Existing",
                null,
                "1 Test St",
                Set.of(TechnicianSkill.HVAC),
                technician.getId(),
                start,
                start.plusHours(2)));
        var overlapping = service.create(new WorkOrderCreateRequest(
                customer.getId(), "Overlap", null, "2 Test St", Set.of(TechnicianSkill.HVAC), null, null, null));
        var adjacent = service.create(new WorkOrderCreateRequest(
                customer.getId(), "Adjacent", null, "3 Test St", Set.of(TechnicianSkill.HVAC), null, null, null));

        assertThatThrownBy(() -> service.assign(
                        overlapping.id(),
                        new WorkOrderAssignRequest(technician.getId(), start.plusHours(1), start.plusHours(3))))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> {
                            assertThat(exception.errorCode())
                                    .isEqualTo(ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT);
                            assertThat(exception.properties())
                                    .containsEntry("conflictingWorkOrderId", existing.id());
                        });

        var result = service.assign(
                adjacent.id(),
                new WorkOrderAssignRequest(technician.getId(), start.plusHours(2), start.plusHours(3)));
        assertThat(result.status()).isEqualTo(WorkOrderStatus.SCHEDULED);
    }

    @Test
    void rejectsMissingWorkOrderStaleVersionAndInactiveUpdateCustomer() {
        UUID missingWorkOrder = UUID.randomUUID();
        assertThatThrownBy(() -> service.get(missingWorkOrder))
                .isInstanceOf(ResourceNotFoundException.class);

        Customer customer = customers.saveAndFlush(customer(true));
        var created = service.create(createRequest(customer.getId()));
        WorkOrderUpdateRequest stale = updateRequest(customer.getId(), created.version() + 1);
        assertThatThrownBy(() -> service.update(created.id(), stale))
                .isInstanceOf(ConcurrentWorkOrderModificationException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).errorCode())
                        .isEqualTo(ErrorCode.CONCURRENT_MODIFICATION));

        Customer inactive = customers.saveAndFlush(customer(false));
        assertThatThrownBy(() -> service.update(
                        created.id(), updateRequest(inactive.getId(), created.version())))
                .isInstanceOf(InactiveWorkOrderCustomerException.class);
    }

    @Test
    void terminalWorkOrdersCannotBeUpdatedOrRepeatedlyCancelled() {
        Customer customer = customers.saveAndFlush(customer(true));
        var created = service.create(createRequest(customer.getId()));
        var cancelled = service.cancel(created.id());

        assertThat(cancelled.status()).isEqualTo(WorkOrderStatus.CANCELLED);
        assertInvalidTransition(() -> service.update(
                cancelled.id(), updateRequest(customer.getId(), cancelled.version())));
        assertInvalidTransition(() -> service.cancel(cancelled.id()));
    }

    @Test
    void startRequiresScheduledAndCompletionUsesInjectedClock() {
        Customer customer = customers.saveAndFlush(customer(true));
        var unscheduled = service.create(createRequest(customer.getId()));
        assertInvalidTransition(() -> service.start(unscheduled.id()));

        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime scheduledStart = OffsetDateTime.parse("2026-09-02T17:00:00Z");
        WorkOrder fixture = workOrders.saveAndFlush(
                WorkOrderTestFixture.scheduled(customer, technician, scheduledStart));

        var started = service.start(fixture.getId());
        assertThat(started.status()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        var completed = service.complete(fixture.getId());
        assertThat(completed.status()).isEqualTo(WorkOrderStatus.COMPLETED);
        assertThat(completed.completedAt())
                .isEqualTo(OffsetDateTime.ofInstant(COMPLETION_INSTANT, ZoneOffset.UTC));
        assertInvalidTransition(() -> service.complete(fixture.getId()));
    }

    private static void assertInvalidTransition(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).errorCode())
                        .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
    }

    private static WorkOrderCreateRequest createRequest(UUID customerId) {
        return new WorkOrderCreateRequest(
                customerId,
                "Replace failed water heater",
                "Customer reports no hot water.",
                "123 Example Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.PLUMBING),
                null,
                null,
                null);
    }

    private static WorkOrderUpdateRequest updateRequest(UUID customerId, long version) {
        return new WorkOrderUpdateRequest(
                customerId,
                "Updated work",
                null,
                "123 Example Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.PLUMBING),
                version);
    }

    private static Customer customer(boolean active) {
        UUID id = UUID.randomUUID();
        Customer customer = new Customer(
                id, "Work", "Customer", "work-" + id + "@example.com", "907-555-0100");
        if (!active) {
            customer.deactivate();
        }
        return customer;
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Field",
                "Technician",
                "tech-" + id + "@example.com",
                "907-555-0200",
                Set.of(TechnicianSkill.HVAC));
    }

    @TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedWorkOrderClock() {
            return Clock.fixed(COMPLETION_INSTANT, ZoneOffset.UTC);
        }
    }
}
