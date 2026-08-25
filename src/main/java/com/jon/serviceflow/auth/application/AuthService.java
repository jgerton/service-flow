package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.auth.api.AccessTokenResponse;
import com.jon.serviceflow.auth.api.CurrentUserResponse;
import com.jon.serviceflow.auth.api.LoginRequest;
import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyPasswordHash;

    public AuthService(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyPasswordHash = passwordEncoder.encode("service-flow-dummy-credential");
    }

    public AccessTokenResponse login(LoginRequest request) {
        var user = users.findByEmail(AppUser.normalizeEmail(request.email()));
        boolean passwordMatches = user
                .map(candidate -> candidate.credentialsMatch(request.password(), passwordEncoder))
                .orElseGet(() -> passwordEncoder.matches(request.password(), dummyPasswordHash));
        if (user.isEmpty() || !user.get().isActive() || !passwordMatches) {
            throw new AuthenticationFailedException();
        }

        JwtService.IssuedToken issued = jwtService.issue(toPrincipal(user.get()));
        return new AccessTokenResponse(issued.value(), issued.expiresInSeconds());
    }

    public CurrentUserResponse currentUser(ServiceFlowPrincipal principal) {
        if (principal == null) {
            throw new AuthenticationFailedException();
        }
        return new CurrentUserResponse(
                principal.userId(),
                principal.email(),
                principal.role(),
                principal.technicianId());
    }

    private static ServiceFlowPrincipal toPrincipal(AppUser user) {
        return new ServiceFlowPrincipal(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.getTechnician() == null ? null : user.getTechnician().getId());
    }
}
