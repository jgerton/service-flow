package com.jon.serviceflow.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ProductionBootstrapAdminConfigurationTest {

    @Test
    void normalizesValidBootstrapCredentials() {
        var credentials = ProductionBootstrapAdminConfiguration.validatedCredentials(
                "  Admin@Example.COM ", "correct-horse-battery-staple");

        assertThat(credentials.email()).isEqualTo("admin@example.com");
        assertThat(credentials.password()).isEqualTo("correct-horse-battery-staple");
    }

    @Test
    void rejectsMissingEmailAndShortPassword() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionBootstrapAdminConfiguration.validatedCredentials(
                        " ", "correct-horse-battery-staple"))
                .withMessageContaining("BOOTSTRAP_ADMIN_EMAIL");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionBootstrapAdminConfiguration.validatedCredentials(
                        "not-an-email", "correct-horse-battery-staple"))
                .withMessageContaining("valid email");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionBootstrapAdminConfiguration.validatedCredentials(
                        "admin@example.com", "too-short"))
                .withMessageContaining("at least 12 characters");
    }

    @Test
    void rejectsPasswordsBeyondBcryptByteLimit() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionBootstrapAdminConfiguration.validatedCredentials(
                        "admin@example.com", "é".repeat(37)))
                .withMessageContaining("72 UTF-8 bytes");
    }
}
