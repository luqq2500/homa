package com.homa.testsupport;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One real Postgres for the whole test run, started on first use and stopped when the JVM exits. Each test asks
 * for a fresh, migrated schema, so tests never see each other's rows.
 */
public final class PostgresTestDatabase {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    private PostgresTestDatabase() {}

    public static String jdbcUrl() {
        return POSTGRES.getJdbcUrl();
    }

    public static String username() {
        return POSTGRES.getUsername();
    }

    public static String password() {
        return POSTGRES.getPassword();
    }

    /** An empty schema, with nothing migrated yet. */
    public static DataSource emptySchema() {
        DataSource dataSource = new DriverManagerDataSource(jdbcUrl(), username(), password());
        JdbcClient admin = JdbcClient.create(dataSource);
        admin.sql("DROP SCHEMA public CASCADE").update();
        admin.sql("CREATE SCHEMA public").update();
        return dataSource;
    }

    /** A schema with every migration applied. */
    public static DataSource freshMigratedSchema() {
        DataSource dataSource = emptySchema();
        Flyway.configure().dataSource(dataSource).load().migrate();
        return dataSource;
    }
}
