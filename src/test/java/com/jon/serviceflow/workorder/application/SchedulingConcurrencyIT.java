package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class SchedulingConcurrencyIT extends PostgreSQLIntegrationTest {

    @Autowired private CustomerRepository customers;
    @Autowired private TechnicianRepository technicians;
    @Autowired private JdbcTemplate database;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void exactlyOneOfTwoConcurrentOverlappingAssignmentsCommits() throws Exception {
        Customer customer = customers.saveAndFlush(new Customer(
                UUID.randomUUID(), "Race", "Customer", "race@example.com", "907-555-0100"));
        Technician technician = technicians.saveAndFlush(new Technician(
                UUID.randomUUID(),
                "Race",
                "Technician",
                "race-tech@example.com",
                "907-555-0101",
                Set.of(TechnicianSkill.HVAC)));
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T17:00:00Z");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch startTogether = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> first = executor.submit(() -> attemptScheduledInsert(
                    UUID.randomUUID(), customer.getId(), technician.getId(), start, ready, startTogether));
            Future<Boolean> second = executor.submit(() -> attemptScheduledInsert(
                    UUID.randomUUID(), customer.getId(), technician.getId(), start.plusMinutes(30), ready, startTogether));

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startTogether.countDown();

            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(database.queryForObject(
                            "SELECT count(*) FROM work_orders WHERE technician_id = ?",
                            Long.class,
                            technician.getId()))
                    .isEqualTo(1L);
        } finally {
            startTogether.countDown();
            executor.shutdownNow();
        }
    }

    private boolean attemptScheduledInsert(
            UUID workOrderId,
            UUID customerId,
            UUID technicianId,
            OffsetDateTime start,
            CountDownLatch ready,
            CountDownLatch startTogether) {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                ready.countDown();
                await(startTogether);
                database.update(
                        """
                        INSERT INTO work_orders (
                            id, customer_id, technician_id, title, service_address,
                            scheduled_start, scheduled_end, status
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, 'SCHEDULED')
                        """,
                        workOrderId,
                        customerId,
                        technicianId,
                        "Concurrent assignment",
                        "1 Race Condition Way",
                        start,
                        start.plusHours(2));
            });
            return true;
        } catch (DataIntegrityViolationException expectedConflict) {
            return false;
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for concurrent scheduling request");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent scheduling request was interrupted", exception);
        }
    }
}
