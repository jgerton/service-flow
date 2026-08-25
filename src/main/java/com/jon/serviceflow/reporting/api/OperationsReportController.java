package com.jon.serviceflow.reporting.api;

import com.jon.serviceflow.reporting.application.OperationsSummaryQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Operational reporting read models")
@PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
public class OperationsReportController {

    private final OperationsSummaryQueryService summaries;

    public OperationsReportController(OperationsSummaryQueryService summaries) {
        this.summaries = summaries;
    }

    @GetMapping("/operations-summary")
    @Operation(
            summary = "Get the operations summary for a date window",
            description = "Roles: ADMIN or DISPATCHER. The window is half-open [from,to); workloads are ordered by technician name then UUID.")
    public OperationsSummaryResponse operationsSummary(
            @io.swagger.v3.oas.annotations.Parameter(description = "Required ISO-8601 offset date-time, inclusive") @RequestParam String from,
            @io.swagger.v3.oas.annotations.Parameter(description = "Required ISO-8601 offset date-time, exclusive and after from") @RequestParam String to) {
        return summaries.getSummary(from, to);
    }
}
