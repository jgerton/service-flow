package com.jon.serviceflow.workorder.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.application.WorkOrderQueryService;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WorkOrderQueryServiceIT extends PostgreSQLIntegrationTest {

    private static final OffsetDateTime NINE = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

    @Autowired private WorkOrderQueryService queries;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private CustomerRepository customers;
    @Autowired private TechnicianRepository technicians;

    private Customer customerOne;
    private Customer customerTwo;
    private Technician technicianOne;
    private Technician technicianTwo;

    @BeforeEach
    void seedScenario() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();

        customerOne = customers.saveAndFlush(customer("one"));
        customerTwo = customers.saveAndFlush(customer("two"));
        technicianOne = technicians.saveAndFlush(technician("one"));
        technicianTwo = technicians.saveAndFlush(technician("two"));
        Technician technicianThree = technicians.saveAndFlush(technician("three"));

        workOrders.save(new WorkOrder(
                UUID.randomUUID(), customerOne, "Unassigned intake", null, "1 Test St", Set.of(TechnicianSkill.PLUMBING)));
        workOrders.save(scheduled(
                "Alpha morning", customerOne, technicianOne, NINE, NINE.plusHours(2), WorkOrderStatus.SCHEDULED));
        workOrders.save(scheduled(
                "Beta afternoon", customerOne, technicianTwo, NINE.plusHours(2), NINE.plusHours(4), WorkOrderStatus.SCHEDULED));
        workOrders.save(scheduled(
                "Gamma active", customerTwo, technicianThree, NINE.plusHours(1), NINE.plusHours(3), WorkOrderStatus.IN_PROGRESS));
        workOrders.flush();
    }

    @Test
    void composesStatusCustomerTechnicianAndAssignmentFilters() {
        var combined = search(
                WorkOrderStatus.SCHEDULED,
                customerOne.getId(),
                technicianOne.getId(),
                null,
                null,
                false,
                null);
        var unassigned = search(null, null, null, null, null, true, null);
        var assigned = search(null, null, null, null, null, false, null);

        assertThat(combined.items()).extracting(WorkOrderResponse::title).containsExactly("Alpha morning");
        assertThat(unassigned.items()).extracting(WorkOrderResponse::title).containsExactly("Unassigned intake");
        assertThat(assigned.totalElements()).isEqualTo(3);
    }

    @Test
    void dateWindowUsesHalfOpenIntersectionSemanticsAndExcludesUnscheduledWork() {
        var elevenToNoon = search(
                null,
                null,
                null,
                NINE.plusHours(2).toString(),
                NINE.plusHours(3).toString(),
                null,
                List.of("title,asc"));
        var endingAtFirstStart = search(
                null, null, null, NINE.minusHours(1).toString(), NINE.toString(), null, null);

        assertThat(elevenToNoon.items())
                .extracting(WorkOrderResponse::title)
                .containsExactly("Beta afternoon", "Gamma active");
        assertThat(endingAtFirstStart.items()).isEmpty();
    }

    @Test
    void supportsOneSidedDateWindows() {
        var afterNoon = search(null, null, null, NINE.plusHours(3).toString(), null, null, null);
        var beforeTen = search(null, null, null, null, NINE.plusHours(1).toString(), null, null);

        assertThat(afterNoon.items()).extracting(WorkOrderResponse::title).containsExactly("Beta afternoon");
        assertThat(beforeTen.items()).extracting(WorkOrderResponse::title).containsExactly("Alpha morning");
    }

    @Test
    void normalizesRepeatableSortAndPagesDeterministically() {
        var firstPage = queries.search(
                null, null, null, null, null, null, 0, 2, List.of("title", "desc", "createdAt", "asc"));
        var secondPage = queries.search(
                null, null, null, null, null, null, 1, 2, List.of("title", "desc", "createdAt", "asc"));

        assertThat(firstPage.items())
                .extracting(WorkOrderResponse::title)
                .containsExactly("Unassigned intake", "Gamma active");
        assertThat(secondPage.items())
                .extracting(WorkOrderResponse::title)
                .containsExactly("Beta afternoon", "Alpha morning");
        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.totalPages()).isEqualTo(2);
    }

    @Test
    void mapsRelationshipsAndSkillsBeforeReadTransactionCloses() {
        var result = search(
                WorkOrderStatus.SCHEDULED,
                customerOne.getId(),
                technicianOne.getId(),
                null,
                null,
                null,
                null);

        assertThat(result.items()).singleElement().satisfies(response -> {
            assertThat(response.customerId()).isEqualTo(customerOne.getId());
            assertThat(response.technicianId()).isEqualTo(technicianOne.getId());
            assertThat(response.requiredSkills()).containsExactly(TechnicianSkill.PLUMBING);
        });
    }

    @Test
    void rejectsMalformedReversedAndUnboundedPageInputs() {
        assertThatThrownBy(() -> queries.search(
                        null, null, null, "September second", null, null, 0, 20, null))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("from"));
        assertThatThrownBy(() -> queries.search(
                        null,
                        null,
                        null,
                        NINE.plusHours(2).toString(),
                        NINE.plusHours(1).toString(),
                        null,
                        0,
                        20,
                        null))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("to"));
        assertThatThrownBy(() -> queries.search(
                        null, null, null, null, null, null, 0, 101, null))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("size"));
    }

    private com.jon.serviceflow.common.api.PageResponse<WorkOrderResponse> search(
            WorkOrderStatus status,
            UUID customerId,
            UUID technicianId,
            String from,
            String to,
            Boolean unassigned,
            List<String> sort) {
        return queries.search(status, customerId, technicianId, from, to, unassigned, 0, 20, sort);
    }

    private static WorkOrder scheduled(
            String title,
            Customer customer,
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end,
            WorkOrderStatus status) {
        return new WorkOrder(
                UUID.randomUUID(),
                customer,
                technician,
                title,
                null,
                "2 Test St",
                Set.of(TechnicianSkill.PLUMBING),
                start,
                end,
                status,
                null);
    }

    private static Customer customer(String label) {
        return new Customer(
                UUID.randomUUID(), "Customer", label, label + "@query.example", "907-555-0100");
    }

    private static Technician technician(String label) {
        return new Technician(
                UUID.randomUUID(),
                "Technician",
                label,
                label + "@tech-query.example",
                "907-555-0200",
                Set.of(TechnicianSkill.PLUMBING));
    }
}
