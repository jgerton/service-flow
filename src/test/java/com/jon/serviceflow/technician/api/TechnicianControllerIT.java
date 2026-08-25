package com.jon.serviceflow.technician.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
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
class TechnicianControllerIT extends PostgreSQLIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TechnicianRepository repository;

    @BeforeEach
    void cleanTechnicians() {
        repository.deleteAll();
        repository.flush();
    }

    @Test
    void createGetUpdateAndStaleUpdateMatchContract() throws Exception {
        String location = create("Alex", "Rivera", " Alex@Example.COM ", "PLUMBING");

        String createdJson = mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alex@example.com"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long version = objectMapper.readTree(createdJson).get("version").asLong();

        mockMvc.perform(put(location)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Alex", "Rivera", "alex@example.com", "HVAC", version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0]").value("HVAC"))
                .andExpect(jsonPath("$.version").value(version + 1));

        mockMvc.perform(put(location)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Stale", "Writer", "alex@example.com", "ELECTRICAL", version)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
    }

    @Test
    void validationUnknownSkillDuplicateAndMissingUseStableErrors() throws Exception {
        create("Alex", "Rivera", "duplicate@example.com", "PLUMBING");

        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Other", "Person", " DUPLICATE@EXAMPLE.COM ", "ELECTRICAL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("", "Person", "bad-email", "TELEPORTATION")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(get("/api/v1/technicians/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void combinedFiltersPagingAndActivationCommandsMatchContract() throws Exception {
        String zulu = create("Alex", "Zulu", "zulu@example.com", "PLUMBING");
        String able = create("Alex", "Able", "able@example.com", "PLUMBING");
        String inactive = create("Alex", "Baker", "baker@example.com", "PLUMBING");
        create("Morgan", "Able", "morgan@example.com", "ELECTRICAL");

        mockMvc.perform(post(inactive + "/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post(inactive + "/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/v1/technicians")
                        .param("q", "alex")
                        .param("active", "true")
                        .param("skill", "PLUMBING")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("able@example.com"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/v1/technicians")
                        .param("sort", "lastName,desc")
                        .param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("zulu@example.com"));

        mockMvc.perform(get("/api/v1/technicians")
                        .param("sort", "lastName,asc", "email,desc")
                        .param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("morgan@example.com"))
                .andExpect(jsonPath("$.items[1].email").value("able@example.com"))
                .andExpect(jsonPath("$.items[2].email").value("baker@example.com"))
                .andExpect(jsonPath("$.items[3].email").value("zulu@example.com"));

        mockMvc.perform(post(inactive + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/v1/technicians").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("size"));
    }

    private String create(String firstName, String lastName, String email, String skill) throws Exception {
        return mockMvc.perform(post("/api/v1/technicians")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(firstName, lastName, email, skill)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn()
                .getResponse()
                .getHeader("Location");
    }

    private static String requestJson(String firstName, String lastName, String email, String skill) {
        return """
                {"firstName":"%s","lastName":"%s","email":"%s",
                 "phone":"907-555-0100","skills":["%s"]}
                """.formatted(firstName, lastName, email, skill);
    }

    private static String updateJson(
            String firstName, String lastName, String email, String skill, long version) {
        return """
                {"firstName":"%s","lastName":"%s","email":"%s","phone":"907-555-0199",
                 "skills":["%s"],"version":%d}
                """.formatted(firstName, lastName, email, skill, version);
    }
}
