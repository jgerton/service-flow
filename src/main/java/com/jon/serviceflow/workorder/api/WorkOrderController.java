package com.jon.serviceflow.workorder.api;

import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.auth.application.ServiceFlowAuthorization;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.application.WorkOrderQueryService;
import com.jon.serviceflow.workorder.application.WorkOrderService;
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
@RequestMapping("/api/v1/work-orders")
@Tag(name = "Work orders", description = "Work-order details and lifecycle management")
public class WorkOrderController {

    private final WorkOrderService commands;
    private final WorkOrderQueryService queries;
    private final ServiceFlowAuthorization authorization;

    public WorkOrderController(
            WorkOrderService commands,
            WorkOrderQueryService queries,
            ServiceFlowAuthorization authorization) {
        this.commands = commands;
        this.queries = queries;
        this.authorization = authorization;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Create a work order", description = "Roles: ADMIN or DISPATCHER.")
    public ResponseEntity<WorkOrderResponse> create(@Valid @RequestBody WorkOrderCreateRequest request) {
        WorkOrderResponse response = commands.create(request);
        return ResponseEntity.created(URI.create("/api/v1/work-orders/" + response.id()))
                .body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@serviceFlowAuthorization.canAccessWorkOrder(#id, authentication)")
    @Operation(summary = "Get a work order", description = "Roles: ADMIN, DISPATCHER, or the assigned TECHNICIAN.")
    public WorkOrderResponse get(@PathVariable UUID id) {
        return commands.get(id);
    }

    @GetMapping
    @Operation(summary = "Search and page work orders", description = "Roles: ADMIN or DISPATCHER; TECHNICIAN results are scoped to the caller.")
    public PageResponse<WorkOrderResponse> search(
            @Parameter(description = "Exact lifecycle status") @RequestParam(required = false) WorkOrderStatus status,
            @Parameter(description = "Exact customer UUID") @RequestParam(required = false) UUID customerId,
            @Parameter(description = "Exact technician UUID; ignored and owner-scoped for technician callers") @RequestParam(required = false) UUID technicianId,
            @Parameter(description = "ISO-8601 offset date-time; with to, selects schedules intersecting [from,to)") @RequestParam(required = false) String from,
            @Parameter(description = "ISO-8601 offset date-time; with from, selects schedules intersecting [from,to)") @RequestParam(required = false) String to,
            @Parameter(description = "When true, select unassigned work orders") @RequestParam(required = false) Boolean unassigned,
            @Parameter(description = "Zero-based page index") @RequestParam(required = false) Integer page,
            @Parameter(description = "Page size from 1 to 100") @RequestParam(required = false) Integer size,
            @Parameter(description = "Repeatable property[,asc|desc] expression; UUID id is appended for deterministic ordering")
                    @RequestParam(required = false)
                    List<String> sort) {
        return queries.search(
                status,
                customerId,
                authorization.scopeWorkOrderTechnician(technicianId),
                from,
                to,
                unassigned,
                page,
                size,
                sort);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Update a work order", description = "Roles: ADMIN or DISPATCHER. The version must match the latest representation.")
    public WorkOrderResponse update(
            @PathVariable UUID id, @Valid @RequestBody WorkOrderUpdateRequest request) {
        return commands.update(id, request);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Assign a technician to a work order", description = "Roles: ADMIN or DISPATCHER. A complete optional schedule may be supplied.")
    public WorkOrderResponse assign(
            @PathVariable UUID id, @Valid @RequestBody WorkOrderAssignRequest request) {
        return commands.assign(id, request);
    }

    @PostMapping("/{id}/unassign")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Remove the technician assignment from a work order", description = "Roles: ADMIN or DISPATCHER. Allowed only before work starts.")
    public WorkOrderResponse unassign(@PathVariable UUID id) {
        return commands.unassign(id);
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Schedule an assigned work order", description = "Roles: ADMIN or DISPATCHER. The half-open schedule must not overlap another assignment.")
    public WorkOrderResponse schedule(
            @PathVariable UUID id, @Valid @RequestBody WorkOrderScheduleRequest request) {
        return commands.schedule(id, request);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Cancel a non-terminal work order", description = "Roles: ADMIN or DISPATCHER.")
    public WorkOrderResponse cancel(@PathVariable UUID id) {
        return commands.cancel(id);
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("@serviceFlowAuthorization.canAccessWorkOrder(#id, authentication)")
    @Operation(summary = "Start a scheduled work order", description = "Roles: ADMIN, DISPATCHER, or the assigned TECHNICIAN.")
    public WorkOrderResponse start(@PathVariable UUID id) {
        return commands.start(id);
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("@serviceFlowAuthorization.canAccessWorkOrder(#id, authentication)")
    @Operation(summary = "Complete an in-progress work order", description = "Roles: ADMIN, DISPATCHER, or the assigned TECHNICIAN.")
    public WorkOrderResponse complete(@PathVariable UUID id) {
        return commands.complete(id);
    }
}
