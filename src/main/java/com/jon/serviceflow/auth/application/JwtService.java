package com.jon.serviceflow.auth.application;

import com.jon.serviceflow.auth.config.JwtProperties;
import com.jon.serviceflow.auth.domain.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String EMAIL_CLAIM = "email";
    private static final String ROLE_CLAIM = "role";
    private static final String TECHNICIAN_ID_CLAIM = "technicianId";

    private final SecretKey signingKey;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        byte[] secret = properties.getSigningSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalArgumentException("JWT signing secret must contain at least 32 UTF-8 bytes for HS256.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret);
    }

    public IssuedToken issue(ServiceFlowPrincipal principal) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(properties.getAccessTokenTtl());
        var builder = Jwts.builder()
                .subject(principal.userId().toString())
                .claim(EMAIL_CLAIM, principal.email())
                .claim(ROLE_CLAIM, principal.role().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt));
        if (principal.technicianId() != null) {
            builder.claim(TECHNICIAN_ID_CLAIM, principal.technicianId().toString());
        }
        String value = builder.signWith(signingKey, Jwts.SIG.HS256).compact();
        return new IssuedToken(value, properties.getAccessTokenTtl().toSeconds());
    }

    public ServiceFlowPrincipal verify(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UUID userId = UUID.fromString(claims.getSubject());
            String email = requireTextClaim(claims, EMAIL_CLAIM);
            UserRole role = UserRole.valueOf(requireTextClaim(claims, ROLE_CLAIM));
            String technicianIdClaim = claims.get(TECHNICIAN_ID_CLAIM, String.class);
            UUID technicianId = technicianIdClaim == null ? null : UUID.fromString(technicianIdClaim);
            return new ServiceFlowPrincipal(userId, email, role, technicianId);
        } catch (JwtException | IllegalArgumentException | NullPointerException exception) {
            throw new AuthenticationFailedException();
        }
    }

    private static String requireTextClaim(Claims claims, String name) {
        String value = claims.get(name, String.class);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required JWT claim is absent.");
        }
        return value;
    }

    public record IssuedToken(String value, long expiresInSeconds) {}
}
