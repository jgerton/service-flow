package com.jon.serviceflow.workorder.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.common.api.GlobalExceptionHandler;
import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.common.api.TraceIdResolver;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.application.WorkOrderQueryService;
import com.jon.serviceflow.workorder.application.WorkOrderService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class WorkOrderControllerStandaloneTest {

    private static final UUID WORK_ORDER_ID = UUID.fromString("8f1256d4-182b-49dd-8901-519831ca97df");
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new WorkOrderController(new StubCommands(), new StubQueries(), null))
                .setControllerAdvice(new GlobalExceptionHandler(new TraceIdResolver()))
                .build();
    }

    @Test
    void createReturnsLocationAndImmutableResponseContract() throws Exception {
        mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId":"7bcd3de4-7942-48aa-ac63-a1d2f380589b",
                                  "title":"Replace failed water heater",
                                  "serviceAddress":"123 Example Ave",
                                  "requiredSkills":["PLUMBING"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/work-orders/" + WORK_ORDER_ID))
                .andExpect(jsonPath("$.id").value(WORK_ORDER_ID.toString()))
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void beanValidationIsAppliedBeforeTheService() throws Exception {
        mockMvc.perform(post("/api/v1/work-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":null,"title":"","serviceAddress":"","requiredSkills":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field == 'customerId')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field == 'title')]").exists());
    }

    @Test
    void assignmentCommandsBindToTheirDedicatedRoutes() throws Exception {
        UUID technicianId = UUID.fromString("8a0de58c-d2db-4a8b-b916-c11546fdd849");

        mockMvc.perform(post("/api/v1/work-orders/{id}/assign", WORK_ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"technicianId":"%s"}
                                """.formatted(technicianId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(WORK_ORDER_ID.toString()));

        mockMvc.perform(post("/api/v1/work-orders/{id}/unassign", WORK_ORDER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(WORK_ORDER_ID.toString()));
    }

    @Test
    void scheduleRequiresACompleteIncreasingDateWindow() throws Exception {
        mockMvc.perform(post("/api/v1/work-orders/{id}/schedule", WORK_ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheduledStart":"2026-09-03T09:00:00-08:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/work-orders/{id}/schedule", WORK_ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scheduledStart":"2026-09-03T09:00:00-08:00",
                                 "scheduledEnd":"2026-09-03T11:00:00-08:00"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(WORK_ORDER_ID.toString()));
    }

    @Test
    void assignmentRejectsAPartialScheduleWindow() throws Exception {
        mockMvc.perform(post("/api/v1/work-orders/{id}/assign", WORK_ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"technicianId":"8a0de58c-d2db-4a8b-b916-c11546fdd849",
                                 "scheduledStart":"2026-09-03T09:00:00-08:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private static WorkOrderResponse response() {
        OffsetDateTime timestamp = OffsetDateTime.parse("2026-09-02T17:00:00Z");
        return new WorkOrderResponse(
                WORK_ORDER_ID,
                UUID.randomUUID(),
                null,
                "Replace failed water heater",
                null,
                "123 Example Ave",
                Set.of(TechnicianSkill.PLUMBING),
                null,
                null,
                WorkOrderStatus.NEW,
                null,
                timestamp,
                timestamp,
                0);
    }

    private static final class StubCommands extends WorkOrderService {

        private StubCommands() {
            super(null, null, null, null, null, null, null, null);
        }

        @Override
        public WorkOrderResponse create(WorkOrderCreateRequest request) {
            return response();
        }

        @Override
        public WorkOrderResponse assign(UUID id, WorkOrderAssignRequest request) {
            return response();
        }

        @Override
        public WorkOrderResponse unassign(UUID id) {
            return response();
        }

        @Override
        public WorkOrderResponse schedule(UUID id, WorkOrderScheduleRequest request) {
            return response();
        }
    }

    private static final class StubQueries extends WorkOrderQueryService {

        private StubQueries() {
            super(null, null);
        }

        @Override
        public PageResponse<WorkOrderResponse> search(
                WorkOrderStatus status,
                UUID customerId,
                UUID technicianId,
                String from,
                String to,
                Boolean unassigned,
                Integer page,
                Integer size,
                List<String> sort) {
            return new PageResponse<>(List.of(), 0, 20, 0, 0);
        }
    }
}
