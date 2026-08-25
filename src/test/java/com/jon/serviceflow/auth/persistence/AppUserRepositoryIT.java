package com.jon.serviceflow.auth.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.auth.domain.AppUser;
import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

class AppUserRepositoryIT extends PostgreSQLIntegrationTest {

    private static final String RAW_PASSWORD = "portfolio-demo-password";

    @Autowired private AppUserRepository users;
    @Autowired private TechnicianRepository technicians;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @BeforeEach
    @AfterEach
    void cleanUsers() {
        users.deleteAll();
    }

    @Test
    void persistsNormalizedIdentityCredentialsAuditAndOptimisticVersion() {
        AppUser saved = users.saveAndFlush(new AppUser(
                UUID.randomUUID(),
                "  Dispatcher@ServiceFlow.Demo ",
                passwordEncoder.encode(RAW_PASSWORD),
                UserRole.DISPATCHER,
                null));

        assertThat(saved.getEmail()).isEqualTo("dispatcher@serviceflow.demo");
        assertThat(saved.getRole()).isEqualTo(UserRole.DISPATCHER);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getTechnician()).isNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.credentialsMatch(RAW_PASSWORD, passwordEncoder)).isTrue();
        assertThat(saved.credentialsMatch("wrong-password", passwordEncoder)).isFalse();
        assertThat(users.findByEmail(AppUser.normalizeEmail(" DISPATCHER@SERVICEFLOW.DEMO ")))
                .get()
                .extracting(AppUser::getId)
                .isEqualTo(saved.getId());

        saved.deactivate();
        AppUser deactivated = users.saveAndFlush(saved);
        assertThat(deactivated.isActive()).isFalse();
        assertThat(deactivated.getVersion()).isGreaterThan(0);
    }

    @Test
    void technicianLinkIsLazyOptionalAndUnique() {
        Technician technician = technicians.saveAndFlush(technician());
        AppUser saved = users.saveAndFlush(new AppUser(
                UUID.randomUUID(),
                "owner@serviceflow.demo",
                passwordEncoder.encode(RAW_PASSWORD),
                UserRole.TECHNICIAN,
                technician));

        boolean linkLoaded = transactions.execute(status -> {
            entityManager.clear();
            AppUser reloaded = entityManager.find(AppUser.class, saved.getId());
            PersistenceUnitUtil persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
            return persistence.isLoaded(reloaded, "technician");
        });
        assertThat(linkLoaded).isFalse();

        AppUser duplicateOwner = new AppUser(
                UUID.randomUUID(),
                "other-owner@serviceflow.demo",
                passwordEncoder.encode(RAW_PASSWORD),
                UserRole.TECHNICIAN,
                technician);
        assertThatThrownBy(() -> users.saveAndFlush(duplicateOwner))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void domainAndDatabaseEnforceRoleLinkHashAndNormalizedEmailInvariants() {
        Technician technician = technicians.saveAndFlush(technician());
        String hash = passwordEncoder.encode(RAW_PASSWORD);

        assertThatThrownBy(() -> new AppUser(
                        UUID.randomUUID(), "tech@example.com", hash, UserRole.TECHNICIAN, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AppUser(
                        UUID.randomUUID(), "admin@example.com", hash, UserRole.ADMIN, technician))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AppUser(
                        UUID.randomUUID(), "admin@example.com", "plain-text", UserRole.ADMIN, null))
                .isInstanceOf(IllegalArgumentException.class);

        assertRawInsertRejected("Not-Normalized@Example.com", hash, "ADMIN", null);
        assertRawInsertRejected("invalid-role@example.com", hash, "OWNER", null);
        assertRawInsertRejected("missing-link@example.com", hash, "TECHNICIAN", null);
        assertRawInsertRejected("forbidden-link@example.com", hash, "DISPATCHER", technician.getId());
        assertRawInsertRejected("bad-hash@example.com", "plain-text", "ADMIN", null);
    }

    @Test
    void bcryptHashInvariantAcceptsStandardCostsAndRejectsOutOfRangeCosts() {
        for (String cost : Set.of("04", "10", "31")) {
            String hash = bcryptShape(cost);
            AppUser user = new AppUser(
                    UUID.randomUUID(), "domain-" + cost + "@example.com", hash, UserRole.ADMIN, null);
            assertThat(user.getEmail()).isEqualTo("domain-" + cost + "@example.com");
            assertRawInsertAccepted("database-" + cost + "@example.com", hash);
        }

        for (String cost : Set.of("00", "03", "32", "99")) {
            String hash = bcryptShape(cost);
            assertThatThrownBy(() -> new AppUser(
                            UUID.randomUUID(), "domain-" + cost + "@example.com", hash, UserRole.ADMIN, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertRawInsertRejected("database-" + cost + "@example.com", hash, "ADMIN", null);
        }
    }

    @Test
    void exposesCredentialVerificationButNeverTheStoredHash() {
        var publicMethodNames = Arrays.stream(AppUser.class.getMethods()).map(Method::getName).toList();
        assertThat(publicMethodNames).contains("credentialsMatch");
        assertThat(publicMethodNames)
                .noneMatch(name -> name.equals("getPassword") || name.equals("getPasswordHash"));
    }

    private void assertRawInsertRejected(String email, String hash, String role, UUID technicianId) {
        assertThatThrownBy(() -> jdbc.update(
                        """
                        INSERT INTO app_users (id, email, password_hash, role, technician_id)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                        UUID.randomUUID(),
                        email,
                        hash,
                        role,
                        technicianId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void assertRawInsertAccepted(String email, String hash) {
        assertThat(jdbc.update(
                        """
                        INSERT INTO app_users (id, email, password_hash, role)
                        VALUES (?, ?, ?, 'ADMIN')
                        """,
                        UUID.randomUUID(),
                        email,
                        hash))
                .isOne();
    }

    private static String bcryptShape(String cost) {
        return "$2a$" + cost + "$" + "A".repeat(53);
    }

    private static Technician technician() {
        UUID id = UUID.randomUUID();
        return new Technician(
                id,
                "Identity",
                "Owner",
                "identity-" + id + "@example.com",
                "907-555-0199",
                Set.of(TechnicianSkill.HVAC));
    }
}
