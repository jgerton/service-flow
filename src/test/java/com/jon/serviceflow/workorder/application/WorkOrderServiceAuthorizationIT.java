package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.auth.application.AuthorizationDeniedException;
import com.jon.serviceflow.auth.application.ServiceFlowPrincipal;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class WorkOrderServiceAuthorizationIT extends PostgreSQLIntegrationTest {

    @Autowired private WorkOrderService service;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private CustomerRepository customers;
    @Autowired private TechnicianRepository technicians;

    @AfterEach
    void clearIdentity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void transactionalServiceRechecksCurrentAssignmentAfterControllerAuthorization() {
        Customer customer = customers.saveAndFlush(new Customer(
                UUID.randomUUID(), "Auth", "Customer", "service-auth@example.com", "907-555-0100"));
        Technician owner = technicians.saveAndFlush(technician("owner"));
        Technician other = technicians.saveAndFlush(technician("other"));
        WorkOrder workOrder = workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(
                customer, owner, OffsetDateTime.parse("2026-09-02T17:00:00Z")));

        authenticate(other);
        assertThatThrownBy(() -> service.get(workOrder.getId()))
                .isInstanceOf(AuthorizationDeniedException.class);
        assertThatThrownBy(() -> service.start(workOrder.getId()))
                .isInstanceOf(AuthorizationDeniedException.class);
        assertThat(workOrders.findById(workOrder.getId()).orElseThrow().getStatus())
                .isEqualTo(WorkOrderStatus.SCHEDULED);

        authenticate(owner);
        assertThat(service.get(workOrder.getId()).technicianId()).isEqualTo(owner.getId());
    }

    private static void authenticate(Technician technician) {
        ServiceFlowPrincipal principal = new ServiceFlowPrincipal(
                UUID.randomUUID(),
                technician.getEmail(),
                UserRole.TECHNICIAN,
                technician.getId());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_TECHNICIAN"))));
    }

    private static Technician technician(String label) {
        return new Technician(
                UUID.randomUUID(),
                "Auth",
                label,
                label + "@service-auth.example",
                "907-555-0101",
                Set.of(TechnicianSkill.HVAC));
    }
}
