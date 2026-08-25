package com.jon.serviceflow.workorder.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.domain.WorkOrderTestFixture;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

@AutoConfigureMockMvc(addFilters = false)
@Import(WorkOrderControllerIT.FixedClockConfiguration.class)
@WithMockUser(roles = "ADMIN")
class WorkOrderControllerIT extends PostgreSQLIntegrationTest {

    private static final Instant COMPLETION_INSTANT = Instant.parse("2026-09-02T19:17:00Z");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private CustomerRepository customers;
    @Autowired private TechnicianRepository technicians;

    @BeforeEach
    void cleanTables() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
    }

    @Test
    void createGetUpdateAndCancelMatchHttpContract() throws Exception {
        Customer customer = customers.saveAndFlush(customer(true));
        Created created = create(customer.getId(), "Replace water heater");

        mockMvc.perform(get(created.location()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Replace water heater"));

        mockMvc.perform(put(created.location())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(customer.getId(), "Updated title", created.version())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.version").value(created.version() + 1));

        mockMvc.perform(post(created.location() + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void listComposesDocumentedFiltersAndRepeatableSort() throws Exception {
        Customer customer = customers.saveAndFlush(customer(true));
        create(customer.getId(), "Zulu unassigned");
        Technician technician = technicians.saveAndFlush(technician());
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T17:00:00Z");
        WorkOrder scheduled = workOrders.saveAndFlush(
                WorkOrderTestFixture.scheduled(customer, technician, start));

        mockMvc.perform(get("/api/v1/work-orders")
                        .param("status", "SCHEDULED")
                        .param("customerId", customer.getId().toString())
                        .param("technicianId", technician.getId().toString())
                        .param("from", start.minusMinutes(30).toString())
                        .param("to", start.plusMinutes(30).toString())
                        .param("unassigned", "false")
                        .param("sort", "title,desc", "createdAt,asc")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(scheduled.getId().toString()))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/work-orders")
                        .param("unassigned", "true")
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Zulu unassigned"));
    }

    @Test
    void scheduledFixtureCanStartAndCompleteWithServerTime() throws Exception {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician());
        WorkOrder scheduled = workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(
                customer, technician, OffsetDateTime.parse("2026-09-02T17:00:00Z")));
        String path = "/api/v1/work-orders/" + scheduled.getId();

        mockMvc.perform(post(path + "/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        mockMvc.perform(post(path + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").value("2026-09-02T19:17:00Z"));
        mockMvc.perform(post(path + "/complete"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void validationAndMalformedFiltersReturnStableProblems() throws Exception {
        mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":null,"title":"","serviceAddress":"","requiredSkills":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(get("/api/v1/work-orders").param("customerId", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(get("/api/v1/work-orders").param("from", "not-a-time"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("from"));
    }

    @Test
    void notFoundInactiveCustomerTerminalAndStaleConflictsAreStable() throws Exception {
        mockMvc.perform(get("/api/v1/work-orders/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        Customer inactive = customers.saveAndFlush(customer(false));
        mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(inactive.getId(), "Inactive customer")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CUSTOMER_INACTIVE"));

        Customer active = customers.saveAndFlush(customer(true));
        Created created = create(active.getId(), "Versioned work");
        mockMvc.perform(put(created.location())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(active.getId(), "First update", created.version())))
                .andExpect(status().isOk());
        mockMvc.perform(put(created.location())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(active.getId(), "Stale update", created.version())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));

        mockMvc.perform(post(created.location() + "/cancel")).andExpect(status().isOk());
        long cancelledVersion = workOrders.findById(created.id()).orElseThrow().getVersion();
        mockMvc.perform(put(created.location())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(active.getId(), "Terminal update", cancelledVersion)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void assignmentSchedulingAndUnassignmentMatchHttpContract() throws Exception {
        Customer customer = customers.saveAndFlush(customer(true));
        Technician technician = technicians.saveAndFlush(technician(TechnicianSkill.PLUMBING));
        Created created = create(customer.getId(), "Assignment commands");

        mockMvc.perform(post(created.location() + "/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"technicianId":"%s"}
                                """.formatted(technician.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.technicianId").value(technician.getId().toString()))
                .andExpect(jsonPath("$.status").value("NEW"));

        mockMvc.perform(post(created.location() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheduledStart":"2026-09-03T09:00:00-08:00",
                                 "scheduledEnd":"2026-09-03T11:00:00-08:00"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.scheduledStart").value("2026-09-03T09:00:00-08:00"));

        mockMvc.perform(post(created.location() + "/unassign"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.technicianId").doesNotExist())
                .andExpect(jsonPath("$.scheduledStart").doesNotExist());
    }

    private Created create(UUID customerId, String title) throws Exception {
        var result = mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(customerId, title)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Created(
                UUID.fromString(body.get("id").asText()),
                result.getResponse().getHeader("Location"),
                body.get("version").asLong());
    }

    private static String createJson(UUID customerId, String title) {
        return """
                {
                  "customerId":"%s",
                  "title":"%s",
                  "description":"Customer reports a problem.",
                  "serviceAddress":"123 Example Ave, Anchorage, AK 99501",
                  "requiredSkills":["PLUMBING"]
                }
                """.formatted(customerId, title);
    }

    private static String updateJson(UUID customerId, String title, long version) {
        return """
                {
                  "customerId":"%s",
                  "title":"%s",
                  "description":"Updated details.",
                  "serviceAddress":"123 Example Ave, Anchorage, AK 99501",
                  "requiredSkills":["PLUMBING"],
                  "version":%d
                }
                """.formatted(customerId, title, version);
    }

    private static Customer customer(boolean active) {
        UUID id = UUID.randomUUID();
        Customer customer = new Customer(
                id, "HTTP", "Customer", "http-" + id + "@example.com", "907-555-0100");
        if (!active) {
            customer.deactivate();
        }
        return customer;
    }

    private static Technician technician() {
        return technician(TechnicianSkill.HVAC);
    }

    private static Technician technician(TechnicianSkill skill) {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "HTTP",
                "Technician",
                "http-tech-" + id + "@example.com",
                "907-555-0200",
                Set.of(skill));
    }

    private record Created(UUID id, String location, long version) {}

    @TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedControllerClock() {
            return Clock.fixed(COMPLETION_INSTANT, ZoneOffset.UTC);
        }
    }
}
