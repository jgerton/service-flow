package com.jon.serviceflow.technician.api;

import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.technician.application.TechnicianService;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.application.TechnicianScheduleQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/technicians")
@Tag(name = "Technicians", description = "Technician contact, skill, and availability management")
public class TechnicianController {

    private final TechnicianService service;
    private final TechnicianScheduleQueryService schedules;

    public TechnicianController(TechnicianService service, TechnicianScheduleQueryService schedules) {
        this.service = service;
        this.schedules = schedules;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a technician", description = "Role: ADMIN.")
    public ResponseEntity<TechnicianResponse> create(@Valid @RequestBody TechnicianCreateRequest request) {
        TechnicianResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/technicians/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Get a technician", description = "Roles: ADMIN or DISPATCHER.")
    public TechnicianResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/schedule")
    @PreAuthorize("@serviceFlowAuthorization.canAccessTechnician(#id, authentication)")
    @Operation(summary = "Get a technician's schedule in a date window", description = "Roles: ADMIN, DISPATCHER, or the linked TECHNICIAN owner.")
    public List<WorkOrderResponse> getSchedule(
            @PathVariable UUID id,
            @Parameter(description = "Required ISO-8601 offset date-time, inclusive") @RequestParam String from,
            @Parameter(description = "Required ISO-8601 offset date-time, exclusive and after from") @RequestParam String to) {
        return schedules.getSchedule(id, from, to);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Search and filter technicians", description = "Roles: ADMIN or DISPATCHER.")
    public PageResponse<TechnicianResponse> search(
            @Parameter(description = "Case-insensitive name or email search") @RequestParam(required = false) String q,
            @Parameter(description = "Exact active-state filter") @RequestParam(required = false) Boolean active,
            @Parameter(description = "Required technician skill") @RequestParam(required = false) TechnicianSkill skill,
            @Parameter(description = "Zero-based page index") @RequestParam(required = false) Integer page,
            @Parameter(description = "Page size from 1 to 100") @RequestParam(required = false) Integer size,
            @Parameter(description = "Repeatable property[,asc|desc] expression")
                    @RequestParam(required = false)
                    List<String> sort) {
        return service.search(q, active, skill, page, size, sort);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a technician", description = "Role: ADMIN. The version must match the latest representation.")
    public TechnicianResponse update(
            @PathVariable UUID id, @Valid @RequestBody TechnicianUpdateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activate a technician", description = "Role: ADMIN.")
    public TechnicianResponse activate(@PathVariable UUID id) {
        return service.activate(id);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate a technician", description = "Role: ADMIN.")
    public TechnicianResponse deactivate(@PathVariable UUID id) {
        return service.deactivate(id);
    }
}
