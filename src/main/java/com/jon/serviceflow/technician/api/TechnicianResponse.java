package com.jon.serviceflow.technician.api;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

public record TechnicianResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Set<TechnicianSkill> skills,
        boolean active,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public TechnicianResponse {
        skills = skills.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(skills));
    }
}
