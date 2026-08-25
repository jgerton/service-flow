package com.jon.serviceflow.auth.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.jon.serviceflow.auth.application.JwtService;
import com.jon.serviceflow.auth.application.ServiceFlowPrincipal;
import com.jon.serviceflow.auth.config.JwtProperties;
import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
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
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AuthorizationMatrixIT extends PostgreSQLIntegrationTest {

    private static final String PASSWORD = "portfolio-auth-password";
    private static final String JWT_SECRET =
            "deterministic-test-signing-secret-never-use-in-production";
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-09-03T17:00:00Z");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AppUserRepository users;
    @Autowired private WorkOrderRepository workOrders;
    @Autowired private TechnicianRepository technicians;
    @Autowired private CustomerRepository customers;

    private Customer customer;
    private Technician ownerTechnician;
    private Technician otherTechnician;
    private AppUser admin;
    private AppUser dispatcher;
    private AppUser owner;
    private AppUser other;
    private WorkOrder ownerWork;
    private WorkOrder otherWork;

    @BeforeEach
    void seedAuthorizationMatrix() {
        users.deleteAll();
        workOrders.deleteAll();
        technicians.deleteAll();
        customers.deleteAll();

        customer = customers.saveAndFlush(customer());
        ownerTechnician = technicians.saveAndFlush(technician("owner"));
        otherTechnician = technicians.saveAndFlush(technician("other"));
        admin = users.saveAndFlush(user("admin", UserRole.ADMIN, null));
        dispatcher = users.saveAndFlush(user("dispatcher", UserRole.DISPATCHER, null));
        owner = users.saveAndFlush(user("owner", UserRole.TECHNICIAN, ownerTechnician));
        other = users.saveAndFlush(user("other", UserRole.TECHNICIAN, otherTechnician));
        ownerWork = workOrders.saveAndFlush(WorkOrderTestFixture.scheduled(customer, ownerTechnician, START));
        otherWork = workOrders.saveAndFlush(
                WorkOrderTestFixture.scheduled(customer, otherTechnician, START.plusHours(3)));
    }

    @Test
    void loginIsPublicMeMapsPrincipalAndDeactivationInvalidatesIssuedToken() throws Exception {
        String token = login(dispatcher.getEmail());

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(dispatcher.getId().toString()))
                .andExpect(jsonPath("$.email").value(dispatcher.getEmail()))
                .andExpect(jsonPath("$.role").value("DISPATCHER"))
                .andExpect(jsonPath("$.technicianId").doesNotExist());

        dispatcher.deactivate();
        users.saveAndFlush(dispatcher);
        expectAuthenticationFailure(get("/api/v1/auth/me").header("Authorization", bearer(token)));
    }

    @Test
    void anonymousMalformedAndExpiredCredentialsReturnStableAuthenticationFailure() throws Exception {
        expectAuthenticationFailure(get("/api/v1/customers"));
        expectAuthenticationFailure(
                get("/api/v1/customers").header("Authorization", "Bearer definitely-not-a-jwt"));

        JwtService expiredIssuer = new JwtService(
                new JwtProperties(JWT_SECRET, Duration.ofMinutes(1)),
                Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC));
        String expired = expiredIssuer
                .issue(new ServiceFlowPrincipal(
                        admin.getId(), admin.getEmail(), UserRole.ADMIN, null))
                .value();
        expectAuthenticationFailure(
                get("/api/v1/customers").header("Authorization", bearer(expired)));
    }

    @Test
    void adminManagementIsAllowedWhileDispatcherIsLimitedToCustomerAndWorkManagement() throws Exception {
        String adminToken = login(admin.getEmail());
        mockMvc.perform(post("/api/v1/technicians")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName":"New","lastName":"Technician",
                                  "email":"new.technician@example.com","phone":"907-555-0188",
                                  "skills":["HVAC"]
                                }
                                """))
                .andExpect(status().isCreated());

        String dispatcherToken = login(dispatcher.getEmail());
        mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", bearer(dispatcherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName":"Dispatch","lastName":"Customer",
                                  "email":"dispatch.customer@example.com","phone":"907-555-0177"
                                }
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/work-orders")
                        .header("Authorization", bearer(dispatcherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createWorkOrderJson(customer.getId(), "Dispatcher-created work")))
                .andExpect(status().isCreated());
        expectAccessDenied(post("/api/v1/technicians/{id}/deactivate", ownerTechnician.getId())
                .header("Authorization", bearer(dispatcherToken)));
    }

    @Test
    void technicianOwnerCanReadScopedWorkAndScheduleThenStartAndCompleteOwnWork() throws Exception {
        String token = login(owner.getEmail());

        mockMvc.perform(get("/api/v1/technicians/{id}/schedule", ownerTechnician.getId())
                        .header("Authorization", bearer(token))
                        .param("from", START.minusHours(1).toString())
                        .param("to", START.plusHours(3).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ownerWork.getId().toString()));
        mockMvc.perform(get("/api/v1/work-orders/{id}", ownerWork.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownerWork.getId().toString()));

        mockMvc.perform(get("/api/v1/work-orders")
                        .header("Authorization", bearer(token))
                        .param("technicianId", otherTechnician.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(ownerWork.getId().toString()));

        mockMvc.perform(post("/api/v1/work-orders/{id}/start", ownerWork.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        mockMvc.perform(post("/api/v1/work-orders/{id}/complete", ownerWork.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void technicianCannotAccessOtherOwnershipOrManagementSurfaces() throws Exception {
        String token = login(other.getEmail());

        expectAccessDenied(get("/api/v1/work-orders/{id}", ownerWork.getId())
                .header("Authorization", bearer(token)));
        expectAccessDenied(get("/api/v1/technicians/{id}/schedule", ownerTechnician.getId())
                .header("Authorization", bearer(token))
                .param("from", START.minusHours(1).toString())
                .param("to", START.plusHours(3).toString()));
        expectAccessDenied(get("/api/v1/customers").header("Authorization", bearer(token)));
        expectAccessDenied(get("/api/v1/reports/operations-summary")
                .header("Authorization", bearer(token))
                .param("from", START.minusDays(1).toString())
                .param("to", START.plusDays(1).toString()));
        expectAccessDenied(post("/api/v1/work-orders/{id}/unassign", otherWork.getId())
                .header("Authorization", bearer(token)));
    }

    private String login(String email) throws Exception {
        var response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn()
                .getResponse();
        JsonNode body = objectMapper.readTree(response.getContentAsString());
        return body.get("accessToken").asText();
    }

    private void expectAuthenticationFailure(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    private void expectAccessDenied(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private AppUser user(String label, UserRole role, Technician technician) {
        return new AppUser(
                UUID.randomUUID(),
                label + "@serviceflow.test",
                passwordEncoder.encode(PASSWORD),
                role,
                technician);
    }

    private static Customer customer() {
        UUID id = UUID.randomUUID();
        return new Customer(id, "Matrix", "Customer", "customer-" + id + "@example.com", "907-555-0100");
    }

    private static Technician technician(String label) {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Matrix",
                label,
                label + "-" + id + "@example.com",
                "907-555-0199",
                Set.of(TechnicianSkill.HVAC));
    }

    private static String createWorkOrderJson(UUID customerId, String title) {
        return """
                {
                  "customerId":"%s","title":"%s","serviceAddress":"1 Matrix Way",
                  "requiredSkills":["HVAC"]
                }
                """.formatted(customerId, title);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
