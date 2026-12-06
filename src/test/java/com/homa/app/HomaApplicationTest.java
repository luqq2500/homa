package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.shared.outbox.OutboxStore;
import com.homa.testsupport.Eventually;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.SampleCreatedIE;
import com.homa.testsupport.TestMedia;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Starts the whole application against a real Postgres: migration, wiring, the scheduled relay and /health. */
class HomaApplicationTest {

    /** Stands in for a context's event listener. */
    public static class Recorder {
        final List<String> heard = new CopyOnWriteArrayList<>();

        @EventListener
        void on(SampleCreatedIE event) {
            heard.add(event.eventId());
        }
    }

    private ConfigurableApplicationContext application;
    private int port;

    @BeforeEach
    void start() throws IOException {
        PostgresTestDatabase.emptySchema();
        port = freePort();
        // Command-line arguments win over application.properties; builder properties would lose to it.
        application = new SpringApplicationBuilder(HomaApplication.class)
                .initializers(context -> ((GenericApplicationContext) context).registerBean(Recorder.class))
                .run(
                        "--server.port=" + port,
                        "--spring.datasource.url=" + PostgresTestDatabase.jdbcUrl(),
                        "--spring.datasource.username=" + PostgresTestDatabase.username(),
                        "--spring.datasource.password=" + PostgresTestDatabase.password(),
                        "--spring.datasource.hikari.connection-timeout=1000",
                        "--homa.provider.identity-number-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                        "--homa.customer.terms-version=2026-12",
                        "--homa.outbox.relay-delay=PT0.1S",
                        "--homa.outbox.grace=PT0S",
                        "--homa.media.bucket=" + TestMedia.BUCKET,
                        "--homa.media.region=" + TestMedia.REGION,
                        "--homa.media.endpoint=" + TestMedia.endpoint(),
                        "--homa.media.access-key=" + TestMedia.ACCESS_KEY,
                        "--homa.media.secret-key=" + TestMedia.SECRET_KEY);
    }

    @AfterEach
    void stop() {
        application.close();
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(),
                        HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void healthEndpointReportsReady() throws Exception {
        HttpResponse<String> health = get("/health");

        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).isEqualTo("{\"status\":\"UP\"}");
        assertThat(application.getBean(JdbcClient.class)
                        .sql("SELECT count(*) FROM information_schema.tables WHERE table_name IN ('outbox', 'processed_message')")
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
    }

    @Test
    void theScheduledRelayDeliversAnEventLeftInTheOutbox() {
        application.getBean(OutboxStore.class).append(SampleCreatedIE.of("left-behind", Instant.now()));

        Eventually.within(Duration.ofSeconds(10), () -> {
            assertThat(application.getBean(Recorder.class).heard).containsExactly("left-behind");
            assertThat(application.getBean(JdbcClient.class)
                            .sql("SELECT delivered_at IS NOT NULL FROM outbox WHERE event_id = 'left-behind'")
                            .query(Boolean.class)
                            .single())
                    .isTrue();
        });
    }
}
