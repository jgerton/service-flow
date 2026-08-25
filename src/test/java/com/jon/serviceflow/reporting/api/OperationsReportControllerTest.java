package com.jon.serviceflow.reporting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.common.api.GlobalExceptionHandler;
import com.jon.serviceflow.common.api.TraceIdResolver;
import com.jon.serviceflow.reporting.application.OperationsSummaryQueryService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OperationsReportControllerTest {

    private StubSummaryQuery summaries;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        summaries = new StubSummaryQuery();
        mockMvc = MockMvcBuilders.standaloneSetup(new OperationsReportController(summaries))
                .setControllerAdvice(new GlobalExceptionHandler(new TraceIdResolver()))
                .build();
    }

    @Test
    void returnsTheImmutableOperationsSummaryShape() throws Exception {
        String from = "2026-09-01T00:00:00-08:00";
        String to = "2026-10-01T00:00:00-08:00";

        mockMvc.perform(get("/api/v1/reports/operations-summary")
                        .param("from", from)
                        .param("to", to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").exists())
                .andExpect(jsonPath("$.to").exists())
                .andExpect(jsonPath("$.scheduled").value(3))
                .andExpect(jsonPath("$.unassigned").value(2))
                .andExpect(jsonPath("$.inProgress").value(1))
                .andExpect(jsonPath("$.completed").value(4))
                .andExpect(jsonPath("$.cancelled").value(1))
                .andExpect(jsonPath("$.technicianWorkloads[0].technicianName")
                        .value("Alex Smith"))
                .andExpect(jsonPath("$.technicianWorkloads[0].scheduled").value(2));

        assertThat(summaries.from).isEqualTo(from);
        assertThat(summaries.to).isEqualTo(to);
    }

    @Test
    void requiresBothWindowParametersAtTheHttpBoundary() throws Exception {
        mockMvc.perform(get("/api/v1/reports/operations-summary")
                        .param("from", "2026-09-01T00:00:00-08:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[0].field").value("to"));
    }

    private static final class StubSummaryQuery extends OperationsSummaryQueryService {
        private String from;
        private String to;

        private StubSummaryQuery() {
            super(null);
        }

        @Override
        public OperationsSummaryResponse getSummary(String from, String to) {
            this.from = from;
            this.to = to;
            return new OperationsSummaryResponse(
                    OffsetDateTime.parse(from),
                    OffsetDateTime.parse(to),
                    3,
                    2,
                    1,
                    4,
                    1,
                    List.of(new TechnicianWorkloadResponse(
                            UUID.fromString("788f52b6-38d2-4ec1-872a-64304a8a207c"),
                            "Alex Smith",
                            2)));
        }
    }
}
