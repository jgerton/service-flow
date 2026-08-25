package com.jon.serviceflow.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.auth.config.JwtProperties;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.common.api.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final Instant NOW = Instant.parse("2026-09-02T17:00:00Z");
    private static final String SECRET = "test-only-signing-key-test-only-signing-key";

    @Test
    void issuesAndVerifiesClockControlledClaimsAndExpiry() {
        JwtService service = service(SECRET, NOW);
        UUID userId = UUID.randomUUID();
        UUID technicianId = UUID.randomUUID();
        var principal = new ServiceFlowPrincipal(
                userId, "tech@example.com", UserRole.TECHNICIAN, technicianId);

        JwtService.IssuedToken issued = service.issue(principal);

        assertThat(issued.expiresInSeconds()).isEqualTo(3600);
        assertThat(service.verify(issued.value())).isEqualTo(principal);
    }

    @Test
    void omitsAnAbsentTechnicianLink() {
        JwtService service = service(SECRET, NOW);
        var principal = new ServiceFlowPrincipal(
                UUID.randomUUID(), "dispatcher@example.com", UserRole.DISPATCHER, null);

        assertThat(service.verify(service.issue(principal).value())).isEqualTo(principal);
    }

    @Test
    void rejectsMalformedExpiredAndWrongSignatureTokensGenerically() {
        JwtService issuer = service(SECRET, NOW);
        String token = issuer.issue(new ServiceFlowPrincipal(
                UUID.randomUUID(), "admin@example.com", UserRole.ADMIN, null)).value();

        assertAuthenticationFailed(() -> issuer.verify("not-a-jwt"));
        assertAuthenticationFailed(() -> service(SECRET, NOW.plus(Duration.ofHours(1)).plusSeconds(1))
                .verify(token));
        assertAuthenticationFailed(() -> service("abcdef0123456789abcdef0123456789", NOW)
                .verify(token));
    }

    @Test
    void rejectsSecretsBelowHs256Strength() {
        assertThatThrownBy(() -> new JwtService(
                        new JwtProperties("too-short", Duration.ofHours(1)),
                        Clock.fixed(NOW, ZoneOffset.UTC)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 UTF-8 bytes");
    }

    private static JwtService service(String secret, Instant now) {
        return new JwtService(
                new JwtProperties(secret, Duration.ofHours(1)),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private static void assertAuthenticationFailed(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(AuthenticationFailedException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(ErrorCode.AUTHENTICATION_FAILED));
    }
}
