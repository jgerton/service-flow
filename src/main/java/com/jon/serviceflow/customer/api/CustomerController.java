package com.jon.serviceflow.customer.api;

import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.customer.application.CustomerService;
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
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers", description = "Customer contact and active-state management")
@PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a customer", description = "Roles: ADMIN or DISPATCHER.")
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/customers/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a customer", description = "Roles: ADMIN or DISPATCHER.")
    public CustomerResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping
    @Operation(summary = "Search and page customers", description = "Roles: ADMIN or DISPATCHER.")
    public PageResponse<CustomerResponse> search(
            @Parameter(description = "Case-insensitive name or email search") @RequestParam(required = false) String q,
            @Parameter(description = "Exact active-state filter") @RequestParam(required = false) Boolean active,
            @Parameter(description = "Zero-based page index") @RequestParam(required = false) Integer page,
            @Parameter(description = "Page size from 1 to 100") @RequestParam(required = false) Integer size,
            @Parameter(description = "Repeatable property[,asc|desc] expression")
                    @RequestParam(required = false)
                    List<String> sort) {
        return service.search(q, active, page, size, sort);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Update a customer's contact details",
            description = "Roles: ADMIN or DISPATCHER. The version must match the latest representation.")
    public CustomerResponse update(
            @PathVariable UUID id, @Valid @RequestBody CustomerUpdateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate a customer", description = "Roles: ADMIN or DISPATCHER.")
    public CustomerResponse activate(@PathVariable UUID id) {
        return service.activate(id);
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate a customer", description = "Roles: ADMIN or DISPATCHER.")
    public CustomerResponse deactivate(@PathVariable UUID id) {
        return service.deactivate(id);
    }
}
