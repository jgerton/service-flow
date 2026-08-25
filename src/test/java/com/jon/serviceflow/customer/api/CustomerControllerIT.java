package com.jon.serviceflow.customer.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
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
class CustomerControllerIT extends PostgreSQLIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private CustomerRepository repository;

    @BeforeEach
    void cleanCustomers() {
        repository.deleteAll();
    }

    @Test
    void createGetAndUpdateFollowHttpContract() throws Exception {
        String location = mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Ada", "Lovelace", " ADA@Example.com ")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/v1/customers/[0-9a-f-]+")))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn()
                .getResponse()
                .getHeader("Location");

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ada"));

        mockMvc.perform(put(location)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Augusta", "Lovelace", "ada@example.com", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Augusta"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put(location)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Stale", "Writer", "ada@example.com", 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
    }

    @Test
    void validationReturnsFieldViolations() throws Exception {
        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":"","email":"not-email","phone":"letters"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[?(@.field == 'firstName')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field == 'lastName')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.violations[?(@.field == 'phone')]").exists());
    }

    @Test
    void duplicateAndMissingCustomersUseStableErrors() throws Exception {
        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Ada", "Lovelace", "duplicate@example.com")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Other", "Person", " DUPLICATE@EXAMPLE.COM ")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        mockMvc.perform(get("/api/v1/customers/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void searchIsFilteredPagedAndDeterministicallySorted() throws Exception {
        create("Zoe", "Anderson", "zoe@example.com");
        String inactiveLocation = create("Amy", "Anderson", "amy@example.com");
        create("Beth", "Baker", "beth@example.com");
        mockMvc.perform(post(inactiveLocation + "/deactivate")).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customers")
                        .param("q", "Ander")
                        .param("active", "true")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("zoe@example.com"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/v1/customers")
                        .param("sort", "lastName,asc", "email,desc")
                        .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("zoe@example.com"))
                .andExpect(jsonPath("$.items[1].email").value("amy@example.com"))
                .andExpect(jsonPath("$.items[2].email").value("beth@example.com"));
    }

    @Test
    void activateAndDeactivateAreIdempotentAndPreserveResource() throws Exception {
        String location = create("Active", "Customer", "active@example.com");

        mockMvc.perform(post(location + "/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post(location + "/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post(location + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get(location)).andExpect(status().isOk());
    }

    @Test
    void invalidPagingAndSortReturnValidationErrors() throws Exception {
        mockMvc.perform(get("/api/v1/customers").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("size"));
        mockMvc.perform(get("/api/v1/customers").param("sort", "active,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("sort"));
    }

    private String create(String firstName, String lastName, String email) throws Exception {
        return mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(firstName, lastName, email)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");
    }

    private static String requestJson(String firstName, String lastName, String email) {
        return """
                {"firstName":"%s","lastName":"%s","email":"%s","phone":"907-555-0100"}
                """.formatted(firstName, lastName, email);
    }

    private static String updateJson(String firstName, String lastName, String email, long version) {
        return """
                {"firstName":"%s","lastName":"%s","email":"%s","phone":"907-555-0100","version":%d}
                """.formatted(firstName, lastName, email, version);
    }
}
