package com.jon.serviceflow.common.config;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class OpenApiHttpIT extends PostgreSQLIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void generatedDocumentDescribesSecurityRolesExamplesCommandsAndFilters() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ServiceFlow API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.security", hasSize(0)))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.requestBody.content['application/json'].examples['dispatcher login']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['200'].content['*/*'].example.tokenType")
                        .value("Bearer"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['401'].content['*/*'].example.code")
                        .value("AUTHENTICATION_FAILED"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.description", containsString("TECHNICIAN")))
                .andExpect(jsonPath("$.components.examples.LoginRequest.value.email")
                        .value("dispatcher@serviceflow.local"))
                .andExpect(jsonPath("$.components.examples.AccessTokenResponse.value.tokenType")
                        .value("Bearer"))
                .andExpect(jsonPath("$.components.examples.WorkOrderCreateRequest.value.requiredSkills[0]")
                        .value("PLUMBING"))
                .andExpect(jsonPath("$.components.examples.ProblemResponse.value.code")
                        .value("TECHNICIAN_SCHEDULE_CONFLICT"))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders'].get.description", containsString("scoped")))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders'].get.parameters[3].name").value("from"))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders'].get.parameters[3].description", containsString("intersecting")))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders'].get.parameters[8].name").value("sort"))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders'].get.parameters[8].description", containsString("deterministic")))
                .andExpect(jsonPath("$.paths['/api/v1/work-orders/{id}/assign'].post.description", containsString("optional schedule")))
                .andExpect(jsonPath("$.paths['/api/v1/reports/operations-summary'].get.description", containsString("ADMIN or DISPATCHER")));
    }
}
