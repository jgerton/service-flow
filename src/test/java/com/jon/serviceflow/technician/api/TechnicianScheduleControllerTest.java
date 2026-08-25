package com.jon.serviceflow.technician.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.common.api.GlobalExceptionHandler;
import com.jon.serviceflow.common.api.TraceIdResolver;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.application.TechnicianScheduleQueryService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TechnicianScheduleControllerTest {

    private static final UUID TECHNICIAN_ID =
            UUID.fromString("6a4433dd-bc51-4324-9244-7f9f79d7c32d");

    private StubScheduleQuery schedules;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        schedules = new StubScheduleQuery();
        mockMvc = MockMvcBuilders.standaloneSetup(new TechnicianController(null, schedules))
                .setControllerAdvice(new GlobalExceptionHandler(new TraceIdResolver()))
                .build();
    }

    @Test
    void bindsRequiredWindowParametersToScheduleQuery() throws Exception {
        String from = "2026-09-03T09:00:00-08:00";
        String to = "2026-09-03T17:00:00-08:00";

        mockMvc.perform(get("/api/v1/technicians/{id}/schedule", TECHNICIAN_ID)
                        .param("from", from)
                        .param("to", to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        assertThat(schedules.technicianId).isEqualTo(TECHNICIAN_ID);
        assertThat(schedules.from).isEqualTo(from);
        assertThat(schedules.to).isEqualTo(to);
    }

    @Test
    void requiresBothWindowParameters() throws Exception {
        mockMvc.perform(get("/api/v1/technicians/{id}/schedule", TECHNICIAN_ID)
                        .param("from", "2026-09-03T09:00:00-08:00"))
                .andExpect(status().isBadRequest());
    }

    private static final class StubScheduleQuery extends TechnicianScheduleQueryService {
        private UUID technicianId;
        private String from;
        private String to;

        private StubScheduleQuery() {
            super(null, null, null);
        }

        @Override
        public List<WorkOrderResponse> getSchedule(UUID technicianId, String from, String to) {
            this.technicianId = technicianId;
            this.from = from;
            this.to = to;
            return List.of();
        }
    }
}
