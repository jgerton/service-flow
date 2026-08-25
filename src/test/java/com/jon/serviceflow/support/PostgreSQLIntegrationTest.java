package com.jon.serviceflow.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Tag("integration")
@SpringBootTest
@ActiveProfiles("test")
public abstract class PostgreSQLIntegrationTest {

    private static final String POSTGRES_IMAGE = "postgres:16-alpine";

    @ServiceConnection
    protected static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(POSTGRES_IMAGE)
                    .withDatabaseName("serviceflow_test")
                    .withUsername("serviceflow_test")
                    .withPassword("serviceflow_test");

    static {
        postgres.start();
    }

    @Autowired
    private JdbcTemplate database;

    @BeforeEach
    void resetSharedDatabase() {
        database.execute("TRUNCATE TABLE work_orders, technicians, customers RESTART IDENTITY CASCADE");
    }
}
