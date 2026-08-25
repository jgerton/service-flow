package com.jon.serviceflow.common.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("production")
class ProductionDataSourceConfiguration {

    @Bean
    DataSource dataSource(
            @Value("${DATABASE_URL}") String databaseUrl,
            @Value("${DATABASE_USERNAME}") String username,
            @Value("${DATABASE_PASSWORD}") String password) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(toJdbcUrl(databaseUrl));
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return dataSource;
    }

    static String toJdbcUrl(String databaseUrl) {
        if (databaseUrl.startsWith("jdbc:postgresql://")) {
            return databaseUrl;
        }

        URI uri = URI.create(databaseUrl);
        if (!"postgresql".equals(uri.getScheme()) || uri.getHost() == null || uri.getPath().length() <= 1) {
            throw new IllegalArgumentException("DATABASE_URL must be a PostgreSQL connection URI");
        }

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                .append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbcUrl.append(':').append(uri.getPort());
        }
        jdbcUrl.append(uri.getRawPath());
        if (uri.getRawQuery() != null) {
            jdbcUrl.append('?').append(uri.getRawQuery());
        }
        return jdbcUrl.toString();
    }
}
