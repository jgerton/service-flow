package com.jon.serviceflow.workorder.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "ADMIN")
class WorkOrderSchedulingControllerAuditIT extends PostgreSQLIntegrationTest {

    private static final String NINE = "2026-09-04T09:00:00Z";
    private static final String TEN = "2026-09-04T10:00:00Z";
    private static final String ELEVEN = "2026-09-04T11:00:00Z";
    private static final String NOON = "2026-09-04T12:00:00Z";
    private static final String ONE = "2026-09-04T13:00:00Z";
    private static final String THREE = "2026-09-04T15:00:00Z";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private TechnicianRepository technicians;
    @Autowired private CustomerRepository customers;

    private Customer customer;

    @BeforeEach
    void cleanAndSeedCustomer() {
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();
        customer = customers.saveAndFlush(customer());
    }

    @Test
    void overlappingAssignmentReturnsStableSchedulingConflictProblem() throws Exception {
        Technician technician = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.PLUMBING), true));
        Created first = create("First appointment");
        Created second = create("Overlapping appointment");

        assign(first, technician.getId(), NINE, ELEVEN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"));

        assign(second, technician.getId(), TEN, NOON)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TECHNICIAN_SCHEDULE_CONFLICT"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void assignmentRejectsInactiveAndUnderSkilledTechniciansWithStableCodes() throws Exception {
        Technician inactive = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.PLUMBING), false));
        Technician underSkilled = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.HVAC), true));
        Created workOrder = create("Skill-sensitive appointment");

        assign(workOrder, inactive.getId(), null, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TECHNICIAN_INACTIVE"));

        assign(workOrder, underSkilled.getId(), null, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TECHNICIAN_SKILL_MISMATCH"));
    }

    @Test
    void terminalWorkOrderRejectsSchedulingCommands() throws Exception {
        Technician technician = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.PLUMBING), true));
        Created workOrder = create("Terminal appointment");
        assign(workOrder, technician.getId(), NINE, ELEVEN).andExpect(status().isOk());
        mockMvc.perform(post(workOrder.location() + "/cancel")).andExpect(status().isOk());

        mockMvc.perform(post(workOrder.location() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(ONE, THREE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        mockMvc.perform(post(workOrder.location() + "/unassign"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void rescheduleExcludesTheCurrentWorkOrderFromConflictDetection() throws Exception {
        Technician technician = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.PLUMBING), true));
        Created workOrder = create("Rescheduled appointment");
        assign(workOrder, technician.getId(), NINE, ELEVEN).andExpect(status().isOk());

        mockMvc.perform(post(workOrder.location() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(TEN, NOON)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.scheduledStart").value(TEN))
                .andExpect(jsonPath("$.scheduledEnd").value(NOON));
    }

    @Test
    void technicianScheduleIsOrderedAndWindowErrorsUseValidationContract() throws Exception {
        Technician technician = technicians.saveAndFlush(technician(Set.of(TechnicianSkill.PLUMBING), true));
        Created afternoon = create("Afternoon appointment");
        Created morning = create("Morning appointment");
        Created midday = create("Midday appointment");
        assign(afternoon, technician.getId(), ONE, THREE).andExpect(status().isOk());
        assign(morning, technician.getId(), NINE, ELEVEN).andExpect(status().isOk());
        assign(midday, technician.getId(), ELEVEN, ONE).andExpect(status().isOk());
        String schedulePath = "/api/v1/technicians/" + technician.getId() + "/schedule";

        mockMvc.perform(get(schedulePath)
                        .param("from", "2026-09-04T08:00:00Z")
                        .param("to", "2026-09-04T16:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(morning.id().toString()))
                .andExpect(jsonPath("$[1].id").value(midday.id().toString()))
                .andExpect(jsonPath("$[2].id").value(afternoon.id().toString()));

        mockMvc.perform(get(schedulePath).param("from", "not-a-time").param("to", THREE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[0].field").value("from"));

        mockMvc.perform(get(schedulePath).param("from", THREE).param("to", NINE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[0].field").value("to"));

        mockMvc.perform(get(schedulePath).param("from", NINE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[0].field").value("to"));
    }

    private Created create(String title) throws Exception {
        var result = mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"%s","title":"%s",
                                 "serviceAddress":"100 Audit Ave, Anchorage, AK 99501",
                                 "requiredSkills":["PLUMBING"]}
                                """.formatted(customer.getId(), title)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Created(
                UUID.fromString(body.get("id").asText()),
                result.getResponse().getHeader("Location"));
    }

    private org.springframework.test.web.servlet.ResultActions assign(
            Created workOrder, UUID technicianId, String start, String end) throws Exception {
        String window = start == null
                ? ""
                : ",\"scheduledStart\":\"" + start + "\",\"scheduledEnd\":\"" + end + "\"";
        return mockMvc.perform(post(workOrder.location() + "/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"technicianId\":\"" + technicianId + "\"" + window + "}"));
    }

    private static String scheduleJson(String start, String end) {
        return "{\"scheduledStart\":\"" + start + "\",\"scheduledEnd\":\"" + end + "\"}";
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Audit", "Customer", "audit-customer-" + id + "@example.com", "907-555-0300");
    }

    private static Technician technician(Set<TechnicianSkill> skills, boolean active) {
        UUID id = UUID.randomUUID();
        Technician technician = new Technician(
                id,
                "Audit",
                "Technician",
                "audit-tech-" + id + "@example.com",
                "907-555-0400",
                skills);
        if (!active) {
            technician.deactivate();
        }
        return technician;
    }

    private record Created(UUID id, String location) {}
}
