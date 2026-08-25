package com.jon.serviceflow.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FailureController())
                .setControllerAdvice(new GlobalExceptionHandler(new TraceIdResolver()))
                .build();
    }

    @Test
    void validationFailureMatchesProblemContract() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .requestAttr(TraceIdResolver.TRACE_ID_ATTRIBUTE, "trace-validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://serviceflow.example/problems/validation-failed"))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.instance").value("/test/validate"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.traceId").value("trace-validation"))
                .andExpect(jsonPath("$.violations[0].field").value("name"))
                .andExpect(jsonPath("$.violations[0].message").value("must not be blank"));
    }

    @Test
    void notFoundMatchesProblemContract() throws Exception {
        mockMvc.perform(get("/test/not-found")
                        .requestAttr(TraceIdResolver.TRACE_ID_ATTRIBUTE, "trace-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Customer abc was not found."))
                .andExpect(jsonPath("$.traceId").value("trace-not-found"));
    }

    @Test
    void conflictUsesStableCodeAndType() throws Exception {
        mockMvc.perform(get("/test/conflict")
                        .requestAttr(TraceIdResolver.TRACE_ID_ATTRIBUTE, "trace-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type")
                        .value("https://serviceflow.example/problems/scheduling-conflict"))
                .andExpect(jsonPath("$.title").value("Scheduling conflict"))
                .andExpect(jsonPath("$.code").value("TECHNICIAN_SCHEDULE_CONFLICT"));
    }

    @Test
    void unexpectedFailureDoesNotLeakExceptionDetails() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try (MDC.MDCCloseable ignored = MDC.putCloseable(TraceIdResolver.TRACE_ID_MDC_KEY, "trace-internal")) {
            mockMvc.perform(get("/test/unexpected")
                            .requestAttr(TraceIdResolver.TRACE_ID_ATTRIBUTE, "trace-internal"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                    .andExpect(jsonPath("$.traceId").value("trace-internal"))
                    .andExpect(content().string(org.hamcrest.Matchers.not(
                            org.hamcrest.Matchers.containsString("database-password"))));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(appender.list).hasSize(1);
        ILoggingEvent event = appender.list.getFirst();
        assertThat(event.getMDCPropertyMap()).containsEntry("traceId", "trace-internal");
        assertThat(event.getFormattedMessage())
                .contains("traceId=trace-internal")
                .doesNotContain("database-password");
    }

    @RestController
    @RequestMapping("/test")
    static class FailureController {

        @PostMapping("/validate")
        void validate(@Valid @RequestBody NameRequest request) {}

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Customer", "abc");
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ApiException(
                    ErrorCode.TECHNICIAN_SCHEDULE_CONFLICT,
                    "The technician is already assigned during the requested time.");
        }

        @GetMapping("/unexpected")
        void unexpected() {
            throw new IllegalStateException("database-password");
        }
    }

    record NameRequest(@NotBlank String name) {}
}
