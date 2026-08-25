package com.jon.serviceflow.workorder.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Tag("integration")
class WorkOrderV4MigrationIT {

    @Test
    void upgradesRepresentativeV3RowsAndEnforcesFinalLifecycleConstraints() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            DriverManagerDataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());

            Flyway v3 = Flyway.configure()
                    .dataSource(dataSource)
                    .target(MigrationVersion.fromVersion("3"))
                    .cleanDisabled(false)
                    .load();
            v3.clean();
            v3.migrate();

            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            UUID customerId = UUID.randomUUID();
            UUID technicianId = UUID.randomUUID();
            jdbc.update(
                    "INSERT INTO customers (id, first_name, last_name, email, phone) VALUES (?, 'Legacy', 'Customer', ?, '907-555-0100')",
                    customerId,
                    customerId + "@example.com");
            jdbc.update(
                    "INSERT INTO technicians (id, first_name, last_name, email, phone) VALUES (?, 'Legacy', 'Technician', ?, '907-555-0199')",
                    technicianId,
                    technicianId + "@example.com");

            OffsetDateTime start = OffsetDateTime.parse("2026-09-02T17:00:00Z");
            OffsetDateTime end = start.plusHours(1);
            UUID partialNew = insert(jdbc, customerId, null, "NEW", start, null);
            UUID scheduledNew = insert(jdbc, customerId, technicianId, "NEW", start, end);
            UUID incompleteScheduled = insert(jdbc, customerId, null, "SCHEDULED", start, end);
            UUID active = insert(jdbc, customerId, technicianId, "IN_PROGRESS", start, end);
            UUID completed = insert(jdbc, customerId, technicianId, "COMPLETED", start, end);
            UUID cancelledHistory = insert(jdbc, customerId, technicianId, "CANCELLED", start, end);
            UUID invalidCancelled = insert(jdbc, customerId, null, "CANCELLED", start, end);

            Flyway.configure()
                    .dataSource(dataSource)
                    .target(MigrationVersion.fromVersion("4"))
                    .load()
                    .migrate();

            assertState(jdbc, partialNew, "NEW", null, false, false);
            assertState(jdbc, scheduledNew, "NEW", technicianId, false, false);
            assertState(jdbc, incompleteScheduled, "NEW", null, false, false);
            assertState(jdbc, active, "IN_PROGRESS", technicianId, true, false);
            assertState(jdbc, completed, "COMPLETED", technicianId, true, true);
            assertState(jdbc, cancelledHistory, "CANCELLED", technicianId, true, false);
            assertState(jdbc, invalidCancelled, "CANCELLED", null, false, false);

            assertThatThrownBy(() -> jdbc.update(
                            "UPDATE work_orders SET scheduled_start = ?, scheduled_end = ? WHERE id = ?",
                            start,
                            end,
                            partialNew))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update(
                            "UPDATE work_orders SET status = 'SCHEDULED' WHERE id = ?", partialNew))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    private static UUID insert(
            JdbcTemplate jdbc,
            UUID customerId,
            UUID technicianId,
            String status,
            OffsetDateTime start,
            OffsetDateTime end) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO work_orders
                    (id, customer_id, technician_id, title, service_address, scheduled_start, scheduled_end, status)
                VALUES (?, ?, ?, ?, '1 Legacy Way', ?, ?, ?)
                """,
                id,
                customerId,
                technicianId,
                "Legacy " + status,
                start,
                end,
                status);
        return id;
    }

    private static void assertState(
            JdbcTemplate jdbc,
            UUID id,
            String status,
            UUID technicianId,
            boolean hasSchedule,
            boolean hasCompletedAt) {
        assertThat(jdbc.queryForObject("SELECT status FROM work_orders WHERE id = ?", String.class, id))
                .isEqualTo(status);
        assertThat(jdbc.queryForObject("SELECT technician_id FROM work_orders WHERE id = ?", UUID.class, id))
                .isEqualTo(technicianId);
        assertThat(jdbc.queryForObject(
                        "SELECT scheduled_start IS NOT NULL AND scheduled_end IS NOT NULL FROM work_orders WHERE id = ?",
                        Boolean.class,
                        id))
                .isEqualTo(hasSchedule);
        assertThat(jdbc.queryForObject(
                        "SELECT completed_at IS NOT NULL FROM work_orders WHERE id = ?", Boolean.class, id))
                .isEqualTo(hasCompletedAt);
    }
}
