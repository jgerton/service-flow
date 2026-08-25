package com.jon.serviceflow.auth.domain;

import com.jon.serviceflow.common.persistence.AuditableVersionedEntity;
import com.jon.serviceflow.technician.domain.Technician;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;

@Entity
@Table(name = "app_users")
public class AppUser extends AuditableVersionedEntity {

    private static final Pattern BCRYPT_HASH =
            Pattern.compile("^\\$2[aby]\\$(?:0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}$");

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id", unique = true)
    private Technician technician;

    @Column(nullable = false)
    private boolean active;

    protected AppUser() {}

    public AppUser(
            UUID id,
            String email,
            String passwordHash,
            UserRole role,
            Technician technician) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.email = normalizeEmail(email);
        this.passwordHash = requireBcryptHash(passwordHash);
        this.role = Objects.requireNonNull(role, "role is required");
        this.technician = technician;
        validateRoleLink(role, technician);
        this.active = true;
    }

    public static String normalizeEmail(String email) {
        String normalized = Objects.requireNonNull(email, "email is required")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("email is required");
        }
        return normalized;
    }

    public boolean credentialsMatch(String rawPassword, PasswordEncoder encoder) {
        Objects.requireNonNull(rawPassword, "password is required");
        return Objects.requireNonNull(encoder, "password encoder is required")
                .matches(rawPassword, passwordHash);
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public Technician getTechnician() {
        return technician;
    }

    public boolean isActive() {
        return active;
    }

    private static String requireBcryptHash(String passwordHash) {
        String value = Objects.requireNonNull(passwordHash, "password hash is required");
        if (!BCRYPT_HASH.matcher(value).matches()) {
            throw new IllegalArgumentException("password hash must be BCrypt encoded");
        }
        return value;
    }

    private static void validateRoleLink(UserRole role, Technician technician) {
        if (role == UserRole.TECHNICIAN && technician == null) {
            throw new IllegalArgumentException("technician users require a technician link");
        }
        if (role != UserRole.TECHNICIAN && technician != null) {
            throw new IllegalArgumentException("only technician users may have a technician link");
        }
    }
}
