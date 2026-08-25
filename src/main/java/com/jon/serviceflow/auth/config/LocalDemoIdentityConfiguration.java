package com.jon.serviceflow.auth.config;

import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTransitionPolicy;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@Profile("local")
@ConditionalOnProperty(
        prefix = "service-flow.demo-identities",
        name = "enabled",
        havingValue = "true")
public class LocalDemoIdentityConfiguration {

    public static final UUID ADMIN_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000001");
    public static final UUID DISPATCHER_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000002");
    public static final UUID TECHNICIAN_USER_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000003");
    public static final UUID TECHNICIAN_ID =
            UUID.fromString("20000000-0000-4000-8000-000000000001");
    public static final UUID PLUMBER_ID =
            UUID.fromString("20000000-0000-4000-8000-000000000002");
    public static final UUID HVAC_TECHNICIAN_ID =
            UUID.fromString("20000000-0000-4000-8000-000000000003");
    public static final UUID CUSTOMER_ID =
            UUID.fromString("30000000-0000-4000-8000-000000000001");

    public static final UUID UNASSIGNED_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000001");
    public static final UUID OVERLAP_CANDIDATE_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000002");
    public static final UUID SCHEDULED_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000003");
    public static final UUID ADJACENT_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000004");
    public static final UUID IN_PROGRESS_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000005");
    public static final UUID COMPLETED_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000006");
    public static final UUID CANCELLED_WORK_ORDER_ID =
            UUID.fromString("40000000-0000-4000-8000-000000000007");

    public static final OffsetDateTime DEMO_DAY_START =
            OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

    public static final String ADMIN_EMAIL = "admin@serviceflow.local";
    public static final String DISPATCHER_EMAIL = "dispatcher@serviceflow.local";
    public static final String TECHNICIAN_EMAIL = "technician@serviceflow.local";

    @Bean("localDemoIdentitySeeder")
    @Profile("local")
    ApplicationRunner localDemoIdentitySeeder(
            AppUserRepository users,
            TechnicianRepository technicians,
            CustomerRepository customers,
            WorkOrderRepository workOrders,
            WorkOrderTransitionPolicy transitions,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactions,
            @Value("${service-flow.demo-identities.password}") String password) {
        return arguments -> transactions.executeWithoutResult(ignored -> {
            Technician technician = technicians.findById(TECHNICIAN_ID)
                    .orElseGet(() -> technicians.saveAndFlush(demoTechnician()));
            Technician plumber = technicians.findById(PLUMBER_ID)
                    .orElseGet(() -> technicians.saveAndFlush(demoPlumber()));
            Technician hvacTechnician = technicians.findById(HVAC_TECHNICIAN_ID)
                    .orElseGet(() -> technicians.saveAndFlush(demoHvacTechnician()));
            Customer customer = customers.findById(CUSTOMER_ID)
                    .orElseGet(() -> customers.saveAndFlush(demoCustomer()));
            createUserIfMissing(users, passwordEncoder, ADMIN_ID, ADMIN_EMAIL, UserRole.ADMIN, null, password);
            createUserIfMissing(
                    users,
                    passwordEncoder,
                    DISPATCHER_ID,
                    DISPATCHER_EMAIL,
                    UserRole.DISPATCHER,
                    null,
                    password);
            createUserIfMissing(
                    users,
                    passwordEncoder,
                    TECHNICIAN_USER_ID,
                    TECHNICIAN_EMAIL,
                    UserRole.TECHNICIAN,
                    technician,
                    password);
            seedWorkOrders(workOrders, transitions, customer, technician, plumber, hvacTechnician);
        });
    }

    private static void seedWorkOrders(
            WorkOrderRepository workOrders,
            WorkOrderTransitionPolicy transitions,
            Customer customer,
            Technician technician,
            Technician plumber,
            Technician hvacTechnician) {
        createWorkOrderIfMissing(
                workOrders,
                newWorkOrder(
                        UNASSIGNED_WORK_ORDER_ID,
                        customer,
                        "Unassigned emergency call",
                        Set.of(TechnicianSkill.ELECTRICAL)));
        createWorkOrderIfMissing(
                workOrders,
                newWorkOrder(
                        OVERLAP_CANDIDATE_ID,
                        customer,
                        "Overlap demonstration candidate",
                        Set.of(TechnicianSkill.PLUMBING)));

        WorkOrder scheduled = newWorkOrder(
                SCHEDULED_WORK_ORDER_ID,
                customer,
                "Replace failed water heater",
                Set.of(TechnicianSkill.PLUMBING));
        scheduled.assign(technician, DEMO_DAY_START, DEMO_DAY_START.plusHours(2), transitions);
        createWorkOrderIfMissing(workOrders, scheduled);

        WorkOrder adjacent = newWorkOrder(
                ADJACENT_WORK_ORDER_ID,
                customer,
                "Adjacent plumbing inspection",
                Set.of(TechnicianSkill.PLUMBING));
        adjacent.assign(
                technician,
                DEMO_DAY_START.plusHours(2),
                DEMO_DAY_START.plusHours(4),
                transitions);
        createWorkOrderIfMissing(workOrders, adjacent);

        WorkOrder inProgress = newWorkOrder(
                IN_PROGRESS_WORK_ORDER_ID,
                customer,
                "Repair leaking supply line",
                Set.of(TechnicianSkill.PLUMBING));
        inProgress.assign(plumber, DEMO_DAY_START, DEMO_DAY_START.plusHours(2), transitions);
        inProgress.start(transitions);
        createWorkOrderIfMissing(workOrders, inProgress);

        WorkOrder completed = newWorkOrder(
                COMPLETED_WORK_ORDER_ID,
                customer,
                "Restore rooftop heating",
                Set.of(TechnicianSkill.HVAC));
        completed.assign(hvacTechnician, DEMO_DAY_START, DEMO_DAY_START.plusHours(2), transitions);
        completed.start(transitions);
        completed.complete(transitions, DEMO_DAY_START.plusHours(2));
        createWorkOrderIfMissing(workOrders, completed);

        WorkOrder cancelled = newWorkOrder(
                CANCELLED_WORK_ORDER_ID,
                customer,
                "Cancelled appliance visit",
                Set.of(TechnicianSkill.APPLIANCE_REPAIR));
        cancelled.assign(
                technician,
                DEMO_DAY_START.plusHours(4),
                DEMO_DAY_START.plusHours(6),
                transitions);
        cancelled.cancel(transitions);
        createWorkOrderIfMissing(workOrders, cancelled);
    }

    private static void createWorkOrderIfMissing(
            WorkOrderRepository workOrders, WorkOrder workOrder) {
        if (!workOrders.existsById(workOrder.getId())) {
            workOrders.save(workOrder);
        }
    }

    private static WorkOrder newWorkOrder(
            UUID id, Customer customer, String title, Set<TechnicianSkill> requiredSkills) {
        return new WorkOrder(
                id,
                customer,
                title,
                "Deterministic local portfolio-demo data.",
                "410 Demo Way, Anchorage, AK 99501",
                requiredSkills);
    }

    private static void createUserIfMissing(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            UUID id,
            String email,
            UserRole role,
            Technician technician,
            String password) {
        if (!users.existsById(id)) {
            users.save(new AppUser(
                    id,
                    email,
                    passwordEncoder.encode(password),
                    role,
                    technician));
        }
    }

    private static Technician demoTechnician() {
        return new Technician(
                TECHNICIAN_ID,
                "Taylor",
                "Technician",
                TECHNICIAN_EMAIL,
                "907-555-0199",
                EnumSet.allOf(TechnicianSkill.class));
    }

    private static Technician demoPlumber() {
        return new Technician(
                PLUMBER_ID,
                "Morgan",
                "Plumber",
                "morgan.plumber@serviceflow.local",
                "907-555-0188",
                Set.of(TechnicianSkill.PLUMBING, TechnicianSkill.CARPENTRY));
    }

    private static Technician demoHvacTechnician() {
        return new Technician(
                HVAC_TECHNICIAN_ID,
                "Casey",
                "HVAC",
                "casey.hvac@serviceflow.local",
                "907-555-0177",
                Set.of(
                        TechnicianSkill.HVAC,
                        TechnicianSkill.ELECTRICAL,
                        TechnicianSkill.APPLIANCE_REPAIR));
    }

    private static Customer demoCustomer() {
        return new Customer(
                CUSTOMER_ID,
                "Aurora",
                "Property Management",
                "dispatch@aurora-properties.local",
                "907-555-0166");
    }
}
