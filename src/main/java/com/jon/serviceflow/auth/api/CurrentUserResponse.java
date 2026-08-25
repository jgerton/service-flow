package com.jon.serviceflow.auth.api;

import com.jon.serviceflow.auth.domain.UserRole;
import java.util.UUID;

public record CurrentUserResponse(
        UUID userId,
        String email,
        UserRole role,
        UUID technicianId) {}
