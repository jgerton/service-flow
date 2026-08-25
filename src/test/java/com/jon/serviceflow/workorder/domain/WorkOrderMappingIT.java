package com.jon.serviceflow.workorder.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceUnitUtil;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class WorkOrderMappingIT extends PostgreSQLIntegrationTest {

    @Autowired private WorkOrderRepository workOrders;

    @Autowired private CustomerRepository customers;

    @Autowired private TechnicianRepository technicians;

    @Autowired private EntityManager entityManager;

    @Autowired private TransactionTemplate transactions;

    @Autowired private WorkOrderMapper mapper;

    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void cleanTables() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
    }

    @Test
    void mapsLifecycleFieldsRelationshipsSkillsAndAuditData() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");
        OffsetDateTime completedAt = start.plusHours(2);
        WorkOrder workOrder = workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(),
                customer,
                technician,
                "Replace failed water heater",
                "Customer reports no hot water.",
                "123 Example Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.PLUMBING, TechnicianSkill.ELECTRICAL),
                start,
                completedAt,
                WorkOrderStatus.COMPLETED,
                completedAt));

        var response = transactions.execute(status -> {
            WorkOrder reloaded = entityManager.find(WorkOrder.class, workOrder.getId());
            return mapper.toDto(reloaded);
        });

        assertThat(response.customerId()).isEqualTo(customer.getId());
        assertThat(response.technicianId()).isEqualTo(technician.getId());
        assertThat(response.requiredSkills())
                .containsExactlyInAnyOrder(TechnicianSkill.PLUMBING, TechnicianSkill.ELECTRICAL);
        assertThat(response.status()).isEqualTo(WorkOrderStatus.COMPLETED);
        assertThat(response.scheduledStart()).isEqualTo(start);
        assertThat(response.scheduledEnd()).isEqualTo(completedAt);
        assertThat(response.completedAt()).isEqualTo(completedAt);
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
        assertThat(response.version()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void relationshipsAndSkillsAreLazy() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");
        WorkOrder saved = workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(),
                customer,
                technician,
                "Inspect furnace",
                null,
                "500 Test Road, Anchorage, AK 99501",
                Set.of(TechnicianSkill.HVAC),
                start,
                start.plusHours(1),
                WorkOrderStatus.SCHEDULED,
                null));

        LazyState state = transactions.execute(status -> {
            entityManager.clear();
            WorkOrder reloaded = entityManager.find(WorkOrder.class, saved.getId());
            PersistenceUnitUtil persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
            return new LazyState(
                    persistence.isLoaded(reloaded, "customer"),
                    persistence.isLoaded(reloaded, "technician"),
                    persistence.isLoaded(reloaded, "requiredSkills"));
        });

        assertThat(state.customerLoaded()).isFalse();
        assertThat(state.technicianLoaded()).isFalse();
        assertThat(state.skillsLoaded()).isFalse();
    }

    @Test
    void initialTechnicianAndScheduleMayBeAbsent() {
        Customer customer = customers.saveAndFlush(customer());
        WorkOrder saved = workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(),
                customer,
                "Inspect furnace",
                null,
                "500 Test Road, Anchorage, AK 99501",
                Set.of(TechnicianSkill.HVAC)));

        WorkOrder reloaded = workOrders.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getTechnician()).isNull();
        assertThat(reloaded.getScheduledStart()).isNull();
        assertThat(reloaded.getScheduledEnd()).isNull();
        assertThat(reloaded.getStatus()).isEqualTo(WorkOrderStatus.NEW);
    }

    @Test
    void requiredSkillsAreQueryable() {
        Customer customer = customers.saveAndFlush(customer());
        WorkOrder plumbing = workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(), customer, "Plumbing", null, "1 Test St", Set.of(TechnicianSkill.PLUMBING)));
        workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(), customer, "Electrical", null, "2 Test St", Set.of(TechnicianSkill.ELECTRICAL)));

        assertThat(workOrders.findAllRequiringSkill(TechnicianSkill.PLUMBING))
                .extracting(WorkOrder::getId)
                .containsExactly(plumbing.getId());
    }

    @Test
    void staleRequiredSkillEditCannotOverwriteAConcurrentEdit() {
        Customer customer = customers.saveAndFlush(customer());
        WorkOrder saved = workOrders.saveAndFlush(new WorkOrder(
                UUID.randomUUID(), customer, "Concurrent skills", null, "4 Test St", Set.of(TechnicianSkill.HVAC)));
        assertThat(saved.getVersion()).isZero();

        WorkOrder firstWriter = transactions.execute(status -> {
            WorkOrder workOrder = entityManager.find(WorkOrder.class, saved.getId());
            workOrder.getRequiredSkills().size();
            return workOrder;
        });
        WorkOrder staleWriter = transactions.execute(status -> {
            WorkOrder workOrder = entityManager.find(WorkOrder.class, saved.getId());
            workOrder.getRequiredSkills().size();
            return workOrder;
        });
        firstWriter.updateDetails(
                customer, "Concurrent skills", null, "4 Test St", Set.of(TechnicianSkill.ELECTRICAL));
        staleWriter.updateDetails(
                customer, "Concurrent skills", null, "4 Test St", Set.of(TechnicianSkill.PLUMBING));

        long committedVersion = transactions.execute(status -> {
            WorkOrder merged = entityManager.merge(firstWriter);
            entityManager.flush();
            return merged.getVersion();
        });
        assertThat(committedVersion).isGreaterThan(saved.getVersion());

        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
                    entityManager.merge(staleWriter);
                    entityManager.flush();
                }))
                .isInstanceOf(OptimisticLockException.class);

        Set<TechnicianSkill> persistedSkills = transactions.execute(status -> Set.copyOf(
                entityManager.find(WorkOrder.class, saved.getId()).getRequiredSkills()));
        assertThat(persistedSkills).containsExactly(TechnicianSkill.ELECTRICAL);
    }

    @Test
    void databaseRejectsPartialScheduleRanges() {
        Customer customer = customers.saveAndFlush(customer());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

        assertThatThrownBy(() -> new WorkOrder(
                        UUID.randomUUID(),
                        customer,
                        null,
                        "Partial schedule",
                        null,
                        "3 Test St",
                        Set.of(TechnicianSkill.HVAC),
                        start,
                        null,
                        WorkOrderStatus.NEW,
                        null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> jdbc.update(
                        """
                        INSERT INTO work_orders
                            (id, customer_id, title, service_address, scheduled_start, status)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """,
                        UUID.randomUUID(),
                        customer.getId(),
                        "Partial schedule",
                        "3 Test St",
                        start,
                        WorkOrderStatus.NEW.name()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Work", "Customer", "work-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Field",
                "Technician",
                "tech-" + id + "@example.com",
                "907-555-0200",
                Set.of(TechnicianSkill.PLUMBING, TechnicianSkill.ELECTRICAL));
    }

    private record LazyState(boolean customerLoaded, boolean technicianLoaded, boolean skillsLoaded) {}
}
