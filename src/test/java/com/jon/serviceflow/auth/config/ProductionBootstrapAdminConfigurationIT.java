package com.jon.serviceflow.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.jon.serviceflow.auth.domain.UserRole;
import com.jon.serviceflow.auth.persistence.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
    "service-flow.bootstrap-admin.enabled=true",
    "service-flow.bootstrap-admin.email=Bootstrap.Admin@Example.COM",
    "service-flow.bootstrap-admin.password=production-bootstrap-password"
})
@ActiveProfiles("production")
class ProductionBootstrapAdminConfigurationIT {

    private static final String EMAIL = "bootstrap.admin@example.com";
    private static final String PASSWORD = "production-bootstrap-password";

    private static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("serviceflow_production_bootstrap_test")
                    .withUsername("serviceflow_production_bootstrap_test")
                    .withPassword("serviceflow_production_bootstrap_test");

    static {
        postgres.start();
    }

    @DynamicPropertySource
    static void productionDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", postgres::getJdbcUrl);
        registry.add("DATABASE_USERNAME", postgres::getUsername);
        registry.add("DATABASE_PASSWORD", postgres::getPassword);
        registry.add("JWT_SIGNING_SECRET", () -> "production-test-signing-secret-production-test");
    }

    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ApplicationContext applicationContext;

    @Autowired
    @Qualifier("productionBootstrapAdminSeeder")
    private ApplicationRunner seeder;

    @Test
    void createsOneActiveAdminAndCanRunRepeatedlyWithoutChangingIt() throws Exception {
        var administrator = users.findByEmail(EMAIL).orElseThrow();
        var originalId = administrator.getId();

        assertThat(administrator.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(administrator.isActive()).isTrue();
        assertThat(administrator.credentialsMatch(PASSWORD, passwordEncoder)).isTrue();
        assertThat(applicationContext.getBeansOfType(InMemoryUserDetailsManager.class)).isEmpty();

        ApplicationArguments noArguments = new DefaultApplicationArguments(new String[0]);
        seeder.run(noArguments);

        assertThat(users.count()).isEqualTo(1);
        assertThat(users.findByEmail(EMAIL))
                .isPresent()
                .get()
                .satisfies(user -> {
                    assertThat(user.getId()).isEqualTo(originalId);
                    assertThat(user.credentialsMatch(PASSWORD, passwordEncoder)).isTrue();
                });

        var inactiveAdministrator = users.findByEmail(EMAIL).orElseThrow();
        inactiveAdministrator.deactivate();
        users.saveAndFlush(inactiveAdministrator);

        assertThatIllegalStateException()
                .isThrownBy(() -> seeder.run(noArguments))
                .withMessageContaining("not an active administrator");
        assertThat(users.findByEmail(EMAIL)).isPresent().get().satisfies(user -> {
            assertThat(user.getId()).isEqualTo(originalId);
            assertThat(user.isActive()).isFalse();
        });
    }
}
