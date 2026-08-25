package com.jon.serviceflow.reporting.api;

import java.time.OffsetDateTime;
import java.util.List;

public record OperationsSummaryResponse(
        OffsetDateTime from,
        OffsetDateTime to,
        long scheduled,
        long unassigned,
        long inProgress,
        long completed,
        long cancelled,
        List<TechnicianWorkloadResponse> technicianWorkloads) {

    public OperationsSummaryResponse {
        technicianWorkloads = List.copyOf(technicianWorkloads);
    }
}
