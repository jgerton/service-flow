package com.jon.serviceflow.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ProductionDataSourceConfigurationTest {

    @Test
    void convertsManagedPostgresUriToJdbcWithoutEmbeddingCredentials() {
        String jdbcUrl = ProductionDataSourceConfiguration.toJdbcUrl(
                "postgresql://service_user:not-logged@private-db:5432/serviceflow?sslmode=require");

        assertThat(jdbcUrl)
                .isEqualTo("jdbc:postgresql://private-db:5432/serviceflow?sslmode=require")
                .doesNotContain("service_user", "not-logged");
    }

    @Test
    void preservesAnExistingJdbcUrl() {
        String jdbcUrl = "jdbc:postgresql://localhost:5432/serviceflow";

        assertThat(ProductionDataSourceConfiguration.toJdbcUrl(jdbcUrl)).isEqualTo(jdbcUrl);
    }

    @Test
    void rejectsNonPostgresOrIncompleteUris() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionDataSourceConfiguration.toJdbcUrl("mysql://db/serviceflow"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ProductionDataSourceConfiguration.toJdbcUrl("postgresql://db"));
    }
}
