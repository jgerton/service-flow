package com.jon.serviceflow.auth.config;

import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Explicitly gated first-administrator provisioning for a new production database.
 *
 * <p>The insert is atomic across multiple application instances and never updates an existing
 * account. Operators should disable the bootstrap after the first healthy deployment.
 */
@Configuration(proxyBeanMethods = false)
@Profile("production")
@ConditionalOnProperty(
        prefix = "service-flow.bootstrap-admin",
        name = "enabled",
        havingValue = "true")
public class ProductionBootstrapAdminConfiguration {

    private static final Logger log =
            LoggerFactory.getLogger(ProductionBootstrapAdminConfiguration.class);
    private static final int MINIMUM_PASSWORD_LENGTH = 12;
    private static final int MAXIMUM_BCRYPT_BYTES = 72;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Bean("productionBootstrapAdminSeeder")
    ApplicationRunner productionBootstrapAdminSeeder(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            @Value("${service-flow.bootstrap-admin.email:}") String configuredEmail,
            @Value("${service-flow.bootstrap-admin.password:}") String configuredPassword) {
        BootstrapCredentials credentials =
                validatedCredentials(configuredEmail, configuredPassword);

        return arguments -> {
            var existing = users.findByEmail(credentials.email());
            if (existing.isPresent()) {
                verifyExisting(existing.get(), credentials.password(), passwordEncoder);
                log.info("Production bootstrap administrator is ready; no account was changed");
                return;
            }

            String passwordHash = passwordEncoder.encode(credentials.password());
            jdbcTemplate.update(
                    """
                    INSERT INTO app_users
                        (id, email, password_hash, role, technician_id, active)
                    VALUES (?, ?, ?, 'ADMIN', NULL, TRUE)
                    ON CONFLICT (email) DO NOTHING
                    """,
                    UUID.randomUUID(),
                    credentials.email(),
                    passwordHash);

            AppUser administrator = users.findByEmail(credentials.email())
                    .orElseThrow(() -> new IllegalStateException(
                            "Production bootstrap administrator could not be created"));
            verifyExisting(administrator, credentials.password(), passwordEncoder);
            log.info("Production bootstrap administrator is ready");
        };
    }

    static BootstrapCredentials validatedCredentials(String email, String password) {
        String normalizedEmail;
        try {
            normalizedEmail = AppUser.normalizeEmail(email);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "BOOTSTRAP_ADMIN_EMAIL must be a non-empty email address", exception);
        }

        if (!EMAIL.matcher(normalizedEmail).matches()) {
            throw new IllegalArgumentException(
                    "BOOTSTRAP_ADMIN_EMAIL must be a valid email address");
        }
        if (password == null || password.length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "BOOTSTRAP_ADMIN_PASSWORD must contain at least 12 characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_BCRYPT_BYTES) {
            throw new IllegalArgumentException(
                    "BOOTSTRAP_ADMIN_PASSWORD must not exceed 72 UTF-8 bytes");
        }
        return new BootstrapCredentials(normalizedEmail, password);
    }

    private static void verifyExisting(
            AppUser user, String password, PasswordEncoder passwordEncoder) {
        if (user.getRole() != UserRole.ADMIN
                || !user.isActive()
                || !user.credentialsMatch(password, passwordEncoder)) {
            throw new IllegalStateException(
                    "Existing bootstrap identity is not an active administrator with the configured credentials");
        }
    }

    record BootstrapCredentials(String email, String password) {}
}
