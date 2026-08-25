package com.jon.serviceflow.reporting.api;

import java.util.UUID;

public record TechnicianWorkloadResponse(
        UUID technicianId,
        String technicianName,
        long scheduled) {}
