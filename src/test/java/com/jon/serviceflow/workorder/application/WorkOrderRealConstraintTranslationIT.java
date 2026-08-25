package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.persistence.DatabaseConstraint;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.api.WorkOrderAssignRequest;
import com.jon.serviceflow.workorder.api.WorkOrderCreateRequest;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.domain.WorkOrderTransitionPolicy;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class WorkOrderRealConstraintTranslationIT extends PostgreSQLIntegrationTest {

    private static final String CONSTRAINT = "work_orders_technician_schedule_excl";
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-09-02T17:00:00Z");

    @Autowired private WorkOrderRepository workOrders;
    @Autowired private CustomerRepository customers;
    @Autowired private TechnicianRepository technicians;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanTables() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
    }

    @Test
    void recognizesTheRealPostgresChainAndTranslatesItThroughWorkOrderService() {
        Customer customer = customers.saveAndFlush(customer());
        Technician technician = technicians.saveAndFlush(technician());
        workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, technician, START));

        Throwable repositoryFailure = catchThrowable(() -> workOrders.saveAndFlush(
                WorkOrderTestFixture.scheduled(customer, technician, START.plusMinutes(30))));

        assertThat(repositoryFailure).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(causeTypes(repositoryFailure))
                .containsSubsequence(
                        DataIntegrityViolationException.class,
                        ConstraintViolationException.class,
                        PSQLException.class);
        ConstraintViolationException hibernateFailure = cause(repositoryFailure, ConstraintViolationException.class);
        PSQLException postgresFailure = cause(repositoryFailure, PSQLException.class);
        assertThat(hibernateFailure.getConstraintName()).isNull();
        assertThat(postgresFailure.getSQLState()).isEqualTo("23P01");
        assertThat(postgresFailure.getServerErrorMessage().getConstraint()).isEqualTo(CONSTRAINT);
        assertThat(DatabaseConstraint.isNamed(repositoryFailure, CONSTRAINT)).isTrue();
        assertThat(DatabaseConstraint.isNamed(repositoryFailure, "some_other_constraint")).isFalse();

        WorkOrderService service = new WorkOrderService(
                workOrders,
                customers,
                technicians,
                new WorkOrderMapper(),
                new WorkOrderTransitionPolicy(),
                Clock.systemUTC(),
                (technicianId, start, end, excludedId) -> Optional.empty(),
                null);
        var candidate = service.create(new WorkOrderCreateRequest(
                customer.getId(),
                "Race-lost candidate",
                null,
                "2 Test St",
                Set.of(TechnicianSkill.HVAC),
                null,
                null,
                null));

        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                        service.assign(
                                candidate.id(),
                                new WorkOrderAssignRequest(
                                        technician.getId(), START.plusMinutes(30), START.plusHours(1)))))
                .isInstanceOfSatisfying(
                        WorkOrderSchedulingConflictException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT));
    }

    private static List<Class<?>> causeTypes(Throwable failure) {
        List<Class<?>> types = new ArrayList<>();
        Throwable current = failure;
        while (current != null) {
            types.add(current.getClass());
            current = current.getCause();
        }
        return types;
    }

    private static <T extends Throwable> T cause(Throwable failure, Class<T> type) {
        Throwable current = failure;
        while (current != null) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            current = current.getCause();
        }
        throw new AssertionError("Missing cause " + type.getName());
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Constraint", "Customer", "customer-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Constraint",
                "Technician",
                "technician-" + id + "@example.com",
                "907-555-0199",
                Set.of(TechnicianSkill.HVAC));
    }
}
