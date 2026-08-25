package com.jon.serviceflow.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jon.serviceflow.auth.api.LoginRequest;
import com.jon.serviceflow.auth.config.JwtProperties;
import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import com.jon.serviceflow.common.api.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private AppUserRepository users;
    private PasswordEncoder passwords;
    private JwtService jwt;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(AppUserRepository.class);
        passwords = new BCryptPasswordEncoder(4);
        jwt = new JwtService(
                new JwtProperties("0123456789abcdef0123456789abcdef", Duration.ofHours(1)),
                Clock.fixed(Instant.parse("2026-09-02T17:00:00Z"), ZoneOffset.UTC));
        service = new AuthService(users, passwords, jwt);
    }

    @Test
    void validLoginNormalizesEmailAndReturnsBearerAccessToken() {
        UUID id = UUID.randomUUID();
        AppUser user = new AppUser(
                id,
                "dispatcher@example.com",
                passwords.encode("correct-password"),
                UserRole.DISPATCHER,
                null);
        when(users.findByEmail("dispatcher@example.com")).thenReturn(Optional.of(user));

        var response = service.login(new LoginRequest(
                "  DISPATCHER@EXAMPLE.COM ", "correct-password"));

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600);
        assertThat(jwt.verify(response.accessToken()))
                .isEqualTo(new ServiceFlowPrincipal(
                        id, "dispatcher@example.com", UserRole.DISPATCHER, null));
    }

    @Test
    void unknownInactiveAndBadPasswordUseTheSameGenericFailure() {
        when(users.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
        assertGenericFailure("unknown@example.com", "any-password");

        AppUser inactive = user("inactive@example.com", "correct-password");
        inactive.deactivate();
        when(users.findByEmail("inactive@example.com")).thenReturn(Optional.of(inactive));
        assertGenericFailure("inactive@example.com", "correct-password");

        AppUser active = user("active@example.com", "correct-password");
        when(users.findByEmail("active@example.com")).thenReturn(Optional.of(active));
        assertGenericFailure("active@example.com", "wrong-password");
    }

    @Test
    void currentUserReturnsOnlyPrincipalIdentityFields() {
        var principal = new ServiceFlowPrincipal(
                UUID.randomUUID(), "admin@example.com", UserRole.ADMIN, null);

        var response = service.currentUser(principal);

        assertThat(response.userId()).isEqualTo(principal.userId());
        assertThat(response.email()).isEqualTo(principal.email());
        assertThat(response.role()).isEqualTo(UserRole.ADMIN);
        assertThat(response.technicianId()).isNull();
    }

    private AppUser user(String email, String password) {
        return new AppUser(
                UUID.randomUUID(), email, passwords.encode(password), UserRole.DISPATCHER, null);
    }

    private void assertGenericFailure(String email, String password) {
        assertThatThrownBy(() -> service.login(new LoginRequest(email, password)))
                .isInstanceOfSatisfying(AuthenticationFailedException.class, exception -> {
                    assertThat(exception.errorCode()).isEqualTo(ErrorCode.AUTHENTICATION_FAILED);
                    assertThat(exception.getMessage()).isEqualTo("The supplied credentials are invalid.");
                });
    }
}
