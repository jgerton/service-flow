package com.jon.serviceflow.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class PostgreSQLSmokeIT extends PostgreSQLIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void startsContextAppliesFlywayAndConnectsToPostgreSQL() {
        String databaseName = jdbcTemplate.queryForObject("select current_database()", String.class);
        Integer successfulMigrations = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        Boolean coreTableExists = jdbcTemplate.queryForObject(
                "select to_regclass('public.work_orders') is not null", Boolean.class);

        assertThat(databaseName).isEqualTo("serviceflow_test");
        assertThat(successfulMigrations).isGreaterThanOrEqualTo(1);
        assertThat(coreTableExists).isTrue();
    }
}
