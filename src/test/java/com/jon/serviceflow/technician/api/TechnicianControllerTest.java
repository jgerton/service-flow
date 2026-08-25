package com.jon.serviceflow.technician.api;

import static com.jon.serviceflow.technician.domain.TechnicianSkill.PLUMBING;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.api.GlobalExceptionHandler;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.common.api.TraceIdResolver;
import com.jon.serviceflow.technician.application.TechnicianService;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TechnicianControllerTest {

    private StubTechnicianService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = new StubTechnicianService();
        mockMvc = MockMvcBuilders.standaloneSetup(new TechnicianController(service, null))
                .setControllerAdvice(new GlobalExceptionHandler(new TraceIdResolver()))
                .build();
    }

    @Test
    void createsTechnicianAndReturnsLocation() throws Exception {
        UUID id = UUID.randomUUID();
        service.createResponse = response(id);

        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequest()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/technicians/" + id))
                .andExpect(jsonPath("$.email").value("alex@example.com"))
                .andExpect(jsonPath("$.skills[0]").value("PLUMBING"));
    }

    @Test
    void returnsFieldViolationsForInvalidContact() throws Exception {
        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":"Smith","email":"bad",
                                 "phone":"abc","skills":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field == 'skills')]").exists());
    }

    @Test
    void rejectsUnknownSkillAsMalformedInput() throws Exception {
        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequest().replace("PLUMBING", "TELEPORTATION")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void translatesDuplicateEmailToStableConflict() throws Exception {
        service.createFailure =
                new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "A technician with that email already exists.");

        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequest()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void missingTechnicianUsesNotFoundContract() throws Exception {
        UUID id = UUID.randomUUID();
        service.getFailure = new ResourceNotFoundException("Technician", id);

        mockMvc.perform(get("/api/v1/technicians/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    private static String validRequest() {
        return """
                {"firstName":"Alex","lastName":"Smith","email":"alex@example.com",
                 "phone":"907-555-0100","skills":["PLUMBING"]}
                """;
    }

    private static TechnicianResponse response(UUID id) {
        OffsetDateTime now = OffsetDateTime.parse("2026-08-24T12:00:00-08:00");
        return new TechnicianResponse(
                id, "Alex", "Smith", "alex@example.com", "907-555-0100", Set.of(PLUMBING), true, 0, now, now);
    }

    private static final class StubTechnicianService extends TechnicianService {
        private TechnicianResponse createResponse;
        private RuntimeException createFailure;
        private RuntimeException getFailure;

        private StubTechnicianService() { super(null, null); }

        @Override
        public TechnicianResponse create(TechnicianCreateRequest request) {
            if (createFailure != null) throw createFailure;
            return createResponse;
        }

        @Override
        public TechnicianResponse get(UUID id) {
            if (getFailure != null) throw getFailure;
            return null;
        }
    }
}
