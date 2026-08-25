package com.jon.serviceflow.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
    "service-flow.demo-identities.enabled=true",
    "service-flow.demo-identities.password=integration-demo-password"
})
@ActiveProfiles("local")
class LocalDemoIdentityConfigurationIT {

    private static final String PASSWORD = "integration-demo-password";

    @ServiceConnection
    private static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("serviceflow_demo_seed_test")
                    .withUsername("serviceflow_demo_seed_test")
                    .withPassword("serviceflow_demo_seed_test");

    static {
        postgres.start();
    }

    @Autowired private AppUserRepository users;
    @Autowired private TechnicianRepository technicians;
    @Autowired private CustomerRepository customers;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("localDemoIdentitySeeder")
    private ApplicationRunner seeder;

    @Test
    void createsFixedBcryptIdentitiesAndCanRunRepeatedly() throws Exception {
        assertIdentity(
                LocalDemoIdentityConfiguration.ADMIN_ID,
                LocalDemoIdentityConfiguration.ADMIN_EMAIL,
                UserRole.ADMIN,
                false);
        assertIdentity(
                LocalDemoIdentityConfiguration.DISPATCHER_ID,
                LocalDemoIdentityConfiguration.DISPATCHER_EMAIL,
                UserRole.DISPATCHER,
                false);
        assertIdentity(
                LocalDemoIdentityConfiguration.TECHNICIAN_USER_ID,
                LocalDemoIdentityConfiguration.TECHNICIAN_EMAIL,
                UserRole.TECHNICIAN,
                true);
        assertThat(technicians.findById(LocalDemoIdentityConfiguration.TECHNICIAN_ID))
                .isPresent()
                .get()
                .extracting(technician -> technician.getEmail())
                .isEqualTo(LocalDemoIdentityConfiguration.TECHNICIAN_EMAIL);
        assertDemoScenario();

        ApplicationArguments noArguments = new DefaultApplicationArguments(new String[0]);
        seeder.run(noArguments);

        assertThat(users.count()).isEqualTo(3);
        assertThat(technicians.count()).isEqualTo(3);
        assertThat(customers.count()).isEqualTo(1);
        assertThat(workOrders.count()).isEqualTo(7);
        assertThat(users.findById(LocalDemoIdentityConfiguration.TECHNICIAN_USER_ID))
                .isPresent()
                .get()
                .extracting(user -> user.getTechnician().getId())
                .isEqualTo(LocalDemoIdentityConfiguration.TECHNICIAN_ID);
    }

    private void assertDemoScenario() {
        assertStatus(LocalDemoIdentityConfiguration.UNASSIGNED_WORK_ORDER_ID, WorkOrderStatus.NEW);
        assertStatus(LocalDemoIdentityConfiguration.OVERLAP_CANDIDATE_ID, WorkOrderStatus.NEW);
        WorkOrder scheduled = assertStatus(
                LocalDemoIdentityConfiguration.SCHEDULED_WORK_ORDER_ID,
                WorkOrderStatus.SCHEDULED);
        WorkOrder adjacent = assertStatus(
                LocalDemoIdentityConfiguration.ADJACENT_WORK_ORDER_ID,
                WorkOrderStatus.SCHEDULED);
        assertStatus(LocalDemoIdentityConfiguration.IN_PROGRESS_WORK_ORDER_ID, WorkOrderStatus.IN_PROGRESS);
        WorkOrder completed = assertStatus(
                LocalDemoIdentityConfiguration.COMPLETED_WORK_ORDER_ID,
                WorkOrderStatus.COMPLETED);
        assertStatus(LocalDemoIdentityConfiguration.CANCELLED_WORK_ORDER_ID, WorkOrderStatus.CANCELLED);

        assertThat(scheduled.getTechnician().getId())
                .isEqualTo(LocalDemoIdentityConfiguration.TECHNICIAN_ID);
        assertThat(scheduled.getScheduledEnd()).isEqualTo(adjacent.getScheduledStart());
        assertThat(completed.getCompletedAt())
                .isEqualTo(LocalDemoIdentityConfiguration.DEMO_DAY_START.plusHours(2));
        assertThat(workOrders.findSchedulingConflicts(
                        LocalDemoIdentityConfiguration.TECHNICIAN_ID,
                        LocalDemoIdentityConfiguration.DEMO_DAY_START.plusHours(1),
                        LocalDemoIdentityConfiguration.DEMO_DAY_START.plusHours(3),
                        LocalDemoIdentityConfiguration.OVERLAP_CANDIDATE_ID))
                .extracting(WorkOrder::getId)
                .containsExactly(
                        LocalDemoIdentityConfiguration.SCHEDULED_WORK_ORDER_ID,
                        LocalDemoIdentityConfiguration.ADJACENT_WORK_ORDER_ID);
    }

    private WorkOrder assertStatus(java.util.UUID id, WorkOrderStatus status) {
        WorkOrder workOrder = workOrders.findById(id).orElseThrow();
        assertThat(workOrder.getStatus()).isEqualTo(status);
        return workOrder;
    }

    private void assertIdentity(
            java.util.UUID id, String email, UserRole role, boolean linkedTechnician) {
        AppUser user = users.findById(id).orElseThrow();
        assertThat(user.getEmail()).isEqualTo(email);
        assertThat(user.getRole()).isEqualTo(role);
        assertThat(user.credentialsMatch(PASSWORD, passwordEncoder)).isTrue();
        assertThat(user.getTechnician() != null).isEqualTo(linkedTechnician);
    }
}
