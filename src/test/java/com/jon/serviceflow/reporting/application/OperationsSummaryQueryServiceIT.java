package com.jon.serviceflow.reporting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.reporting.api.TechnicianWorkloadResponse;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class OperationsSummaryQueryServiceIT extends PostgreSQLIntegrationTest {

    private static final OffsetDateTime FROM = OffsetDateTime.parse("2026-09-04T10:00:00Z");
    private static final OffsetDateTime TO = OffsetDateTime.parse("2026-09-04T14:00:00Z");
    private static final UUID CUSTOMER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID ALICE_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID ZOE_ID = UUID.fromString("20000000-0000-0000-0000-000000000003");
    private static final UUID EDGE_ID = UUID.fromString("20000000-0000-0000-0000-000000000004");

    @Autowired private OperationsSummaryQueryService summaries;
    @Autowired private JdbcTemplate database;

    @BeforeEach
    void seedScenario() {
        insertCustomer();
        insertTechnician(ALICE_ID, "Alice", "Alpha");
        insertTechnician(BOB_ID, "Bob", "Alpha");
        insertTechnician(ZOE_ID, "Zoe", "Zulu");
        insertTechnician(EDGE_ID, "Boundary", "Only");

        insertWorkOrder("Scheduled overlap", ZOE_ID, "SCHEDULED", hour(9), hour(11), null, hour(8));
        insertWorkOrder("Ends at from", EDGE_ID, "SCHEDULED", hour(8), hour(10), null, hour(8));
        insertWorkOrder("Starts at to", ZOE_ID, "SCHEDULED", hour(14), hour(15), null, hour(8));
        insertWorkOrder("In progress", ALICE_ID, "IN_PROGRESS", hour(12), hour(15), null, hour(8));
        insertWorkOrder("Cancelled overlap", ALICE_ID, "CANCELLED", hour(11), hour(12), null, hour(8));
        insertWorkOrder("Completed at from", BOB_ID, "COMPLETED", hour(10), hour(11), FROM, hour(8));
        insertWorkOrder("Completed at to", BOB_ID, "COMPLETED", hour(14), hour(15), TO, hour(8));
        insertWorkOrder("Unassigned before end", null, "NEW", null, null, null, hour(13));
        insertWorkOrder("Unassigned at end", null, "NEW", null, null, null, TO);
    }

    @Test
    void appliesDocumentedHalfOpenWindowAndSnapshotRules() {
        var summary = summaries.getSummary(FROM.toString(), TO.toString());

        assertThat(summary.from()).isEqualTo(FROM);
        assertThat(summary.to()).isEqualTo(TO);
        assertThat(summary.scheduled()).isEqualTo(1);
        assertThat(summary.inProgress()).isEqualTo(1);
        assertThat(summary.cancelled()).isEqualTo(1);
        assertThat(summary.completed()).isEqualTo(1);
        assertThat(summary.unassigned()).isEqualTo(1);
    }

    @Test
    void workloadIncludesIntersectingNonCancelledSchedulesAndIsNameThenIdOrdered() {
        var workloads = summaries.getSummary(FROM.toString(), TO.toString()).technicianWorkloads();

        assertThat(workloads)
                .extracting(TechnicianWorkloadResponse::technicianId)
                .containsExactly(ALICE_ID, BOB_ID, ZOE_ID);
        assertThat(workloads)
                .extracting(TechnicianWorkloadResponse::technicianName)
                .containsExactly("Alice Alpha", "Bob Alpha", "Zoe Zulu");
        assertThat(workloads)
                .extracting(TechnicianWorkloadResponse::scheduled)
                .containsExactly(1L, 1L, 1L);
    }

    @Test
    void rejectsMissingMalformedAndNonIncreasingWindows() {
        assertThatThrownBy(() -> summaries.getSummary(null, TO.toString()))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("from"));
        assertThatThrownBy(() -> summaries.getSummary("not-a-time", TO.toString()))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("from"));
        assertThatThrownBy(() -> summaries.getSummary(TO.toString(), FROM.toString()))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("to"));
        assertThatThrownBy(() -> summaries.getSummary(FROM.toString(), FROM.toString()))
                .isInstanceOfSatisfying(InvalidPageRequestException.class,
                        exception -> assertThat(exception.field()).isEqualTo("to"));
    }

    private void insertCustomer() {
        database.update(
                """
                insert into customers (id, first_name, last_name, email, phone)
                values (?, 'Report', 'Customer', 'report-customer@example.com', '907-555-0500')
                """,
                CUSTOMER_ID);
    }

    private void insertTechnician(UUID id, String firstName, String lastName) {
        database.update(
                """
                insert into technicians (id, first_name, last_name, email, phone)
                values (?, ?, ?, ?, '907-555-0600')
                """,
                id,
                firstName,
                lastName,
                id + "@report.example");
    }

    private void insertWorkOrder(
            String title,
            UUID technicianId,
            String status,
            OffsetDateTime scheduledStart,
            OffsetDateTime scheduledEnd,
            OffsetDateTime completedAt,
            OffsetDateTime createdAt) {
        database.update(
                """
                insert into work_orders (
                    id, customer_id, technician_id, title, service_address, status,
                    scheduled_start, scheduled_end, completed_at, created_at, updated_at)
                values (?, ?, ?, ?, '1 Report Ave', ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                CUSTOMER_ID,
                technicianId,
                title,
                status,
                scheduledStart,
                scheduledEnd,
                completedAt,
                createdAt,
                createdAt);
    }

    private static OffsetDateTime hour(int hour) {
        return OffsetDateTime.parse("2026-09-04T%02d:00:00Z".formatted(hour));
    }
}
