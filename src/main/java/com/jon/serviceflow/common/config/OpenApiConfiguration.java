package com.jon.serviceflow.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI serviceFlowOpenApi() {
        var problemSchema = new ObjectSchema()
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema().format("int32"))
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri"))
                .addProperty("code", new StringSchema())
                .addProperty("traceId", new StringSchema())
                .addProperty("violations", new ArraySchema().items(new ObjectSchema()));

        Components components = new Components()
                .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("JWT access token returned by POST /api/v1/auth/login."))
                .addSchemas("Problem", problemSchema)
                .addExamples("LoginRequest", example(Map.of(
                        "email", "dispatcher@serviceflow.local",
                        "password", "serviceflow-demo")))
                .addExamples("AccessTokenResponse", example(Map.of(
                        "accessToken", "header.payload.signature",
                        "tokenType", "Bearer",
                        "expiresIn", 3600)))
                .addExamples("WorkOrderCreateRequest", example(Map.of(
                        "customerId", "7bcd3de4-7942-48aa-ac63-a1d2f380589b",
                        "title", "Replace failed water heater",
                        "description", "Customer reports no hot water.",
                        "serviceAddress", "123 Example Ave, Anchorage, AK 99501",
                        "requiredSkills", List.of("PLUMBING"))))
                .addExamples("ProblemResponse", example(Map.of(
                        "type", "https://serviceflow.example/problems/scheduling-conflict",
                        "title", "Scheduling conflict",
                        "status", 409,
                        "detail", "The technician is already assigned during the requested time.",
                        "instance", "/api/v1/work-orders/9b32/schedule",
                        "code", "TECHNICIAN_SCHEDULE_CONFLICT",
                        "conflictingWorkOrderId", "7a51f582-0988-4fee-9127-d67c0d847c01",
                        "traceId", "01JEXAMPLE",
                        "violations", List.of())));

        return new OpenAPI()
                .info(new Info()
                        .title("ServiceFlow API")
                        .version("v1")
                        .description("Field-service work-order scheduling and dispatch API."))
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    @Bean
    OpenApiCustomizer publicLoginSecurityOverride() {
        return openApi -> {
            var login = openApi.getPaths().get("/api/v1/auth/login");
            if (login != null && login.getPost() != null) {
                login.getPost().setSecurity(List.of());
            }
        };
    }

    private static Example example(Object value) {
        return new Example().value(value);
    }
}
