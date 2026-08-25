package com.jon.serviceflow.reporting.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.auth.application.JwtService;
import com.jon.serviceflow.auth.application.ServiceFlowPrincipal;
import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class OperationsReportControllerIT extends PostgreSQLIntegrationTest {

    private static final OffsetDateTime FROM = OffsetDateTime.parse("2026-09-04T10:00:00Z");
    private static final OffsetDateTime TO = OffsetDateTime.parse("2026-09-04T14:00:00Z");
    private static final UUID CUSTOMER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID ALICE_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID ZOE_ID = UUID.fromString("20000000-0000-0000-0000-000000000003");

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate database;
    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService tokens;

    @ParameterizedTest(name = "{0} bearer token can read the operations summary")
    @EnumSource(value = UserRole.class, names = {"ADMIN", "DISPATCHER"})
    void authorizedManagementRolesReceiveThePostgreSqlBackedSummary(UserRole role) throws Exception {
        seedReportScenario();
        AppUser user = users.saveAndFlush(new AppUser(
                UUID.randomUUID(),
                role.name().toLowerCase() + "@report.test",
                passwordEncoder.encode("report-test-password"),
                role,
                null));
        String token = tokens.issue(new ServiceFlowPrincipal(
                        user.getId(), user.getEmail(), user.getRole(), null))
                .value();

        mockMvc.perform(get("/api/v1/reports/operations-summary")
                        .header("Authorization", "Bearer " + token)
                        .param("from", FROM.toString())
                        .param("to", TO.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09-04T10:00:00Z"))
                .andExpect(jsonPath("$.to").value("2026-09-04T14:00:00Z"))
                .andExpect(jsonPath("$.scheduled").value(1))
                .andExpect(jsonPath("$.unassigned").value(1))
                .andExpect(jsonPath("$.inProgress").value(1))
                .andExpect(jsonPath("$.completed").value(1))
                .andExpect(jsonPath("$.cancelled").value(1))
                .andExpect(jsonPath("$.technicianWorkloads.length()").value(3))
                .andExpect(jsonPath("$.technicianWorkloads[0].technicianId")
                        .value(ALICE_ID.toString()))
                .andExpect(jsonPath("$.technicianWorkloads[0].technicianName")
                        .value("Alice Alpha"))
                .andExpect(jsonPath("$.technicianWorkloads[0].scheduled").value(1))
                .andExpect(jsonPath("$.technicianWorkloads[1].technicianId")
                        .value(BOB_ID.toString()))
                .andExpect(jsonPath("$.technicianWorkloads[1].technicianName")
                        .value("Bob Alpha"))
                .andExpect(jsonPath("$.technicianWorkloads[1].scheduled").value(1))
                .andExpect(jsonPath("$.technicianWorkloads[2].technicianId")
                        .value(ZOE_ID.toString()))
                .andExpect(jsonPath("$.technicianWorkloads[2].technicianName")
                        .value("Zoe Zulu"))
                .andExpect(jsonPath("$.technicianWorkloads[2].scheduled").value(1));
    }

    private void seedReportScenario() {
        database.update(
                """
                insert into customers (id, first_name, last_name, email, phone)
                values (?, 'Report', 'Customer', 'report-http-customer@example.com', '907-555-0500')
                """,
                CUSTOMER_ID);
        insertTechnician(ALICE_ID, "Alice", "Alpha");
        insertTechnician(BOB_ID, "Bob", "Alpha");
        insertTechnician(ZOE_ID, "Zoe", "Zulu");

        insertWorkOrder("Scheduled overlap", ZOE_ID, "SCHEDULED", hour(9), hour(11), null, hour(8));
        insertWorkOrder("In progress", ALICE_ID, "IN_PROGRESS", hour(12), hour(15), null, hour(8));
        insertWorkOrder("Cancelled overlap", ALICE_ID, "CANCELLED", hour(11), hour(12), null, hour(8));
        insertWorkOrder("Completed at from", BOB_ID, "COMPLETED", hour(10), hour(11), FROM, hour(8));
        insertWorkOrder("Unassigned before end", null, "NEW", null, null, null, hour(13));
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
                id + "@report-http.example");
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
