package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.auth.domain.UserRole;
import java.security.Principal;
import java.util.Objects;
import java.util.UUID;

public record ServiceFlowPrincipal(
        UUID userId,
        String email,
        UserRole role,
        UUID technicianId) implements Principal {

    public ServiceFlowPrincipal {
        Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(email, "email is required");
        Objects.requireNonNull(role, "role is required");
    }

    @Override
    public String getName() {
        return email;
    }
}
