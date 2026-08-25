package com.jon.serviceflow.workorder.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public record WorkOrderCreateRequest(
        @NotNull @Schema(description = "Active customer UUID") UUID customerId,
        @NotBlank @Size(max = 150) @Schema(example = "Replace failed water heater") String title,
        @Size(max = 4000) String description,
        @NotBlank @Size(max = 255) @Schema(example = "123 Example Ave, Anchorage, AK 99501") String serviceAddress,
        @NotEmpty @Schema(description = "Skills all assigned technicians must possess") Set<@NotNull TechnicianSkill> requiredSkills,
        @Schema(description = "Optional initial technician assignment") UUID technicianId,
        @Schema(description = "Optional initial schedule start; requires technicianId and scheduledEnd") OffsetDateTime scheduledStart,
        @Schema(description = "Optional exclusive initial schedule end") OffsetDateTime scheduledEnd) {

    public WorkOrderCreateRequest {
        title = trim(title);
        description = trimToNull(description);
        serviceAddress = trim(serviceAddress);
        requiredSkills = immutableSet(requiredSkills);
    }

    @JsonIgnore
    @AssertTrue(message = "scheduledStart and scheduledEnd must either both be provided or both be omitted")
    public boolean isScheduleComplete() {
        return (scheduledStart == null) == (scheduledEnd == null);
    }

    @JsonIgnore
    @AssertTrue(message = "scheduledEnd must be after scheduledStart")
    public boolean isScheduleRangeValid() {
        return scheduledStart == null || scheduledEnd == null || scheduledEnd.isAfter(scheduledStart);
    }

    @JsonIgnore
    @AssertTrue(message = "technicianId is required when a schedule is provided")
    public boolean isScheduledTechnicianPresent() {
        return scheduledStart == null || technicianId != null;
    }

    private static Set<TechnicianSkill> immutableSet(Set<TechnicianSkill> values) {
        return values == null
                ? null
                : Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String trimToNull(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
