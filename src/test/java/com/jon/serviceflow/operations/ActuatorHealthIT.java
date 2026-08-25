package com.jon.serviceflow.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroup;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroups;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc(addFilters = false)
class ActuatorHealthIT extends PostgreSQLIntegrationTest {

    @Autowired private HealthEndpoint healthEndpoint;
    @Autowired private HealthEndpointGroups healthEndpointGroups;
    @Autowired private MockMvc mockMvc;

    @Test
    void databaseContributesToOverallReadiness() {
        assertThat(healthEndpoint.health().getStatus()).isEqualTo(Status.UP);
        HealthEndpointGroup readiness = healthEndpointGroups.get("readiness");
        assertThat(readiness).isNotNull();
        assertThat(readiness.isMember("readinessState")).isTrue();
        assertThat(readiness.isMember("db")).isTrue();
    }

    @Test
    void publicHealthResponseDoesNotExposeComponentDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void readinessIsUpWithoutExposingDatabaseDetails() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void infoIdentifiesTheRunningApplicationWithoutSecrets() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("service-flow"))
                .andExpect(jsonPath("$.app.description").value("Work-order scheduling and dispatch API"))
                .andExpect(jsonPath("$.app.password").doesNotExist())
                .andExpect(jsonPath("$.app.signing-secret").doesNotExist());
    }
}
