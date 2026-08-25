package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component("serviceFlowAuthorization")
public class ServiceFlowAuthorization {

    private final WorkOrderRepository workOrders;

    public ServiceFlowAuthorization(WorkOrderRepository workOrders) {
        this.workOrders = workOrders;
    }

    public boolean canAccessTechnician(UUID technicianId, Authentication authentication) {
        if (isManagement(authentication)) {
            return true;
        }
        ServiceFlowPrincipal principal = principal(authentication);
        return principal != null && technicianId.equals(principal.technicianId());
    }

    public boolean canAccessWorkOrder(UUID workOrderId, Authentication authentication) {
        if (isManagement(authentication)) {
            return true;
        }
        ServiceFlowPrincipal principal = principal(authentication);
        return principal != null
                && principal.technicianId() != null
                && workOrders.existsByIdAndTechnician_Id(workOrderId, principal.technicianId());
    }

    public UUID scopeWorkOrderTechnician(UUID requestedTechnicianId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isManagement(authentication)) {
            return requestedTechnicianId;
        }
        ServiceFlowPrincipal principal = principal(authentication);
        if (principal == null || principal.technicianId() == null) {
            throw new AuthorizationDeniedException();
        }
        return principal.technicianId();
    }

    public void requireCurrentWorkOrderAccess(WorkOrder workOrder) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || isManagement(authentication)) {
            return;
        }
        ServiceFlowPrincipal principal = principal(authentication);
        if (principal == null
                || principal.technicianId() == null
                || workOrder.getTechnician() == null
                || !principal.technicianId().equals(workOrder.getTechnician().getId())) {
            throw new AuthorizationDeniedException();
        }
    }

    private static boolean isManagement(Authentication authentication) {
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                                || authority.getAuthority().equals("ROLE_DISPATCHER"));
    }

    private static ServiceFlowPrincipal principal(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof ServiceFlowPrincipal principal
                && principal.role() == UserRole.TECHNICIAN
                ? principal
                : null;
    }
}
