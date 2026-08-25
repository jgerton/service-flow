package com.jon.serviceflow.auth.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "service-flow.security.jwt")
public class JwtProperties {

    @NotBlank
    @Size(min = 32, message = "must contain at least 32 characters for HS256")
    private String signingSecret;

    @NotNull
    private Duration accessTokenTtl = Duration.ofHours(1);

    public JwtProperties() {}

    public JwtProperties(String signingSecret, Duration accessTokenTtl) {
        this.signingSecret = signingSecret;
        this.accessTokenTtl = accessTokenTtl;
        validateTtl(accessTokenTtl);
    }

    public String getSigningSecret() {
        return signingSecret;
    }

    public void setSigningSecret(String signingSecret) {
        this.signingSecret = signingSecret;
    }

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public void setAccessTokenTtl(Duration accessTokenTtl) {
        validateTtl(accessTokenTtl);
        this.accessTokenTtl = accessTokenTtl;
    }

    private static void validateTtl(Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("JWT access-token TTL must be positive.");
        }
    }
}
