package com.jon.serviceflow.workorder.api;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public record WorkOrderUpdateRequest(
        @NotNull UUID customerId,
        @NotBlank @Size(max = 150) String title,
        @Size(max = 4000) String description,
        @NotBlank @Size(max = 255) String serviceAddress,
        @NotEmpty Set<@NotNull TechnicianSkill> requiredSkills,
        @NotNull @PositiveOrZero Long version) {

    public WorkOrderUpdateRequest {
        title = trim(title);
        description = trimToNull(description);
        serviceAddress = trim(serviceAddress);
        requiredSkills = requiredSkills == null
                ? null
                : Collections.unmodifiableSet(new LinkedHashSet<>(requiredSkills));
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String trimToNull(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
