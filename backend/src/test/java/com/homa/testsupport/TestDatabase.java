package com.homa.testsupport;

import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One Postgres 16 per test JVM, migrated with the application's own migrations. It is a Testcontainers container, or the
 * database named by HOMA_TEST_DB_URL (with HOMA_TEST_DB_USER and HOMA_TEST_DB_PASSWORD) where Docker is not available.
 * With neither, a test is skipped, unless HOMA_REQUIRE_DATABASE=true as in CI, where it fails instead.
 */
public final class TestDatabase {

    private static DriverManagerDataSource dataSource;

    private TestDatabase() {}

    public static synchronized DataSource dataSource() {
        if (dataSource == null) {
            DriverManagerDataSource opened = open();
            Flyway.configure().dataSource(opened).locations("classpath:db/migration").load().migrate();
            dataSource = opened;
        }
        return dataSource;
    }

    public static String url() {
        dataSource();
        return dataSource.getUrl();
    }

    public static String username() {
        dataSource();
        return dataSource.getUsername();
    }

    public static String password() {
        dataSource();
        return dataSource.getPassword();
    }

    /** Empties every table the migrations and the tests created, so each test starts from nothing. */
    public static void empty() {
        JdbcClient jdbc = JdbcClient.create(dataSource());
        List<String> tables = jdbc.sql("""
                select quote_ident(tablename) from pg_tables
                where schemaname = 'public' and tablename <> 'flyway_schema_history'
                """).query(String.class).list();
        if (!tables.isEmpty()) {
            jdbc.sql("truncate table " + String.join(", ", tables) + " restart identity").update();
        }
    }

    private static DriverManagerDataSource open() {
        String url = System.getenv("HOMA_TEST_DB_URL");
        if (url != null && !url.isBlank()) {
            return new DriverManagerDataSource(url, System.getenv("HOMA_TEST_DB_USER"), System.getenv("HOMA_TEST_DB_PASSWORD"));
        }
        if (DockerClientFactory.instance().isDockerAvailable()) {
            PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");
            postgres.start();
            return new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        }
        String reason = "Integration tests need Docker (Testcontainers) or HOMA_TEST_DB_URL naming a Postgres 16 database";
        if ("true".equals(System.getenv("HOMA_REQUIRE_DATABASE"))) {
            throw new IllegalStateException(reason);
        }
        Assumptions.abort(reason);
        throw new IllegalStateException(reason);
    }
}
