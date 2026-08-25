package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TechnicianScheduleQueryServiceIT extends PostgreSQLIntegrationTest {

    private static final OffsetDateTime NINE = OffsetDateTime.parse("2026-09-03T09:00:00-08:00");

    @Autowired private TechnicianScheduleQueryService schedules;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private TechnicianRepository technicians;
    @Autowired private CustomerRepository customers;

    private Technician technician;
    private WorkOrder first;
    private WorkOrder second;

    @BeforeEach
    void seedSchedule() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();

        Customer customer = customers.saveAndFlush(new Customer(
                UUID.randomUUID(), "Schedule", "Customer", "schedule.customer@example.com", "907-555-0110"));
        technician = technicians.saveAndFlush(new Technician(
                UUID.randomUUID(),
                "Schedule",
                "Technician",
                "schedule.technician@example.com",
                "907-555-0120",
                Set.of(TechnicianSkill.HVAC)));
        Technician otherTechnician = technicians.saveAndFlush(new Technician(
                UUID.randomUUID(),
                "Other",
                "Technician",
                "other.technician@example.com",
                "907-555-0130",
                Set.of(TechnicianSkill.HVAC)));

        workOrders.save(WorkOrderTestFixture.scheduled(customer, technician, NINE.minusHours(2)));
        first = workOrders.save(WorkOrderTestFixture.scheduled(customer, technician, NINE));
        second = workOrders.save(WorkOrderTestFixture.scheduled(customer, technician, NINE.plusHours(2)));
        workOrders.save(WorkOrderTestFixture.scheduled(customer, technician, NINE.plusHours(4)));
        workOrders.save(WorkOrderTestFixture.scheduled(customer, otherTechnician, NINE.plusHours(1)));
        workOrders.flush();
    }

    @Test
    void returnsOnlyIntersectingWorkOrderedByStartThenId() {
        var result = schedules.getSchedule(
                technician.getId(), NINE.plusHours(1).toString(), NINE.plusHours(3).toString());

        assertThat(result).extracting(WorkOrderResponse::id).containsExactly(first.getId(), second.getId());
    }

    @Test
    void treatsTheWindowAsHalfOpenAtBothBoundaries() {
        var result = schedules.getSchedule(
                technician.getId(), NINE.toString(), NINE.plusHours(4).toString());

        assertThat(result).extracting(WorkOrderResponse::id).containsExactly(first.getId(), second.getId());
    }

    @Test
    void rejectsMalformedOrNonIncreasingWindows() {
        assertThatThrownBy(() -> schedules.getSchedule(technician.getId(), "tomorrow", NINE.toString()))
                .isInstanceOf(InvalidPageRequestException.class);
        assertThatThrownBy(() -> schedules.getSchedule(
                        technician.getId(), NINE.plusHours(1).toString(), NINE.toString()))
                .isInstanceOf(InvalidPageRequestException.class);
    }

    @Test
    void verifiesTechnicianExistenceEvenWhenTheScheduleWouldBeEmpty() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> schedules.getSchedule(
                        missing, NINE.toString(), NINE.plusHours(1).toString()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
