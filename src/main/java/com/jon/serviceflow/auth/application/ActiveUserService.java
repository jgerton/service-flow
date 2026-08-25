package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ActiveUserService {

    private final AppUserRepository users;

    public ActiveUserService(AppUserRepository users) {
        this.users = users;
    }

    public ServiceFlowPrincipal requireCurrent(ServiceFlowPrincipal tokenPrincipal) {
        AppUser user = users.findById(tokenPrincipal.userId())
                .orElseThrow(AuthenticationFailedException::new);
        if (!user.isActive()) {
            throw new AuthenticationFailedException();
        }
        ServiceFlowPrincipal current = new ServiceFlowPrincipal(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.getTechnician() == null ? null : user.getTechnician().getId());
        if (!current.equals(tokenPrincipal)) {
            throw new AuthenticationFailedException();
        }
        return current;
    }
}
