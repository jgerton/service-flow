package com.jon.serviceflow.workorder.domain;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

public final class WorkOrderTestFixture {

    private WorkOrderTestFixture() {}

    public static WorkOrder scheduled(
            Customer customer, Technician technician, OffsetDateTime start) {
        return new WorkOrder(
                UUID.randomUUID(),
                customer,
                technician,
                "Scheduled fixture",
                null,
                "100 Fixture Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.HVAC),
                start,
                start.plusHours(2),
                WorkOrderStatus.SCHEDULED,
                null);
    }
}
