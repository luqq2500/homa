package com.homa.testsupport;

import com.homa.app.HomaApplication;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The whole application, started against the shared Postgres, with Google's keys, Support's email and the three
 * gateways pointed at stand-ins. Tests talk to it over real HTTP.
 */
public final class RunningHoma implements AutoCloseable {

    public static final String SUPPORT_EMAIL = "support@homa.test";
    public static final String TERMS_VERSION = "2026-12";
    public static final String PAYMENT_WEBHOOK_SECRET = "whsec-test-secret";

    /** What the application answered. */
    public record Response(int status, String body) {

        public JsonNode json() {
            return new JsonMapper().readTree(body);
        }
    }

    private final ConfigurableApplicationContext application;
    private final int port;
    private final HttpClient http = HttpClient.newHttpClient();

    private RunningHoma(ConfigurableApplicationContext application, int port) {
        this.application = application;
        this.port = port;
    }

    public static RunningHoma start(
            StubGateway googleKeys, StubGateway identity, StubGateway payments, StubGateway calendar, Clock clock) {
        PostgresTestDatabase.emptySchema();
        int port = freePort();
        String key = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
        ConfigurableApplicationContext application = new SpringApplicationBuilder(HomaApplication.class)
                .initializers(context -> context.getBeanFactory().registerSingleton("clock", clock))
                .run(
                        "--server.port=" + port,
                        "--spring.datasource.url=" + PostgresTestDatabase.jdbcUrl(),
                        "--spring.datasource.username=" + PostgresTestDatabase.username(),
                        "--spring.datasource.password=" + PostgresTestDatabase.password(),
                        "--spring.datasource.hikari.connection-timeout=2000",
                        "--homa.provider.identity-number-key=" + key,
                        "--homa.customer.terms-version=" + TERMS_VERSION,
                        "--homa.payment.webhook-secret=" + PAYMENT_WEBHOOK_SECRET,
                        "--homa.reservation.expiry-delay=PT1H",
                        "--homa.reservation.reminder-delay=PT1H",
                        "--homa.payment.release-delay=PT1H",
                        "--homa.payment.retry-delay=PT1H",
                        "--homa.provider.support-agents=" + SUPPORT_EMAIL,
                        "--homa.provider.calendar-sync-delay=PT1H",
                        "--homa.signin.google.audience=" + TestSignIn.CLIENT,
                        "--homa.signin.google.keys-url=" + googleKeys.url() + "/keys",
                        "--homa.gateway.identity.url=" + identity.url(),
                        "--homa.gateway.identity.api-key=identity-key",
                        "--homa.gateway.payments.url=" + payments.url(),
                        "--homa.gateway.payments.api-key=payments-key",
                        "--homa.gateway.calendar.url=" + calendar.url(),
                        "--homa.gateway.calendar.api-key=calendar-key",
                        "--homa.media.bucket=" + TestMedia.BUCKET,
                        "--homa.media.region=" + TestMedia.REGION,
                        "--homa.media.endpoint=" + TestMedia.endpoint(),
                        "--homa.media.access-key=" + TestMedia.ACCESS_KEY,
                        "--homa.media.secret-key=" + TestMedia.SECRET_KEY);
        return new RunningHoma(application, port);
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public <T> T bean(Class<T> type) {
        return application.getBean(type);
    }

    /** Empties every table except Homa's presets, so the next test starts with nothing. */
    public void forgetEverything() {
        JdbcClient jdbc = bean(JdbcClient.class);
        List<String> tables = jdbc.sql("SELECT tablename FROM pg_tables WHERE schemaname = 'public'"
                        + " AND tablename NOT IN ('preset', 'flyway_schema_history')")
                .query(String.class)
                .list();
        truncateWithRetries(jdbc, "TRUNCATE " + String.join(", ", tables) + " CASCADE");
    }

    /**
     * A schedule reading reservations at the same moment can deadlock with the truncate, and Postgres picks one of the two
     * to fail. Truncating again is safe, so a test never fails because of it.
     */
    private static void truncateWithRetries(JdbcClient jdbc, String truncate) {
        for (int attempt = 1; ; attempt++) {
            try {
                jdbc.sql(truncate).update();
                return;
            } catch (PessimisticLockingFailureException e) {
                if (attempt == 5) {
                    throw e;
                }
            }
        }
    }

    public Response get(String path, String token) {
        return send("GET", path, token, null);
    }

    public Response post(String path, String token, String json) {
        return send("POST", path, token, json);
    }

    public Response put(String path, String token, String json) {
        return send("PUT", path, token, json, null, null);
    }

    public Response delete(String path, String token) {
        return send("DELETE", path, token, null);
    }

    /** A POST that carries one more header, such as the signature the payment gateway puts on a confirmation. */
    public Response post(String path, String header, String headerValue, String json) {
        return send("POST", path, null, json, header, headerValue);
    }

    /**
     * What a phone does with the place it was given for a photo: sends the file straight to storage, not through the
     * application. Gives the status storage answered with.
     */
    public int upload(String uploadUrl, String contentType, byte[] file) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(uploadUrl))
                .header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(file))
                .build();
        try {
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** What a link to a photo gives back: the status and the file, with no sign-in, because the link itself is the permission. */
    public record Download(int status, byte[] file) {}

    public Download download(String viewUrl) {
        try {
            HttpResponse<byte[]> response = http.send(
                    HttpRequest.newBuilder(URI.create(viewUrl)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            return new Download(response.statusCode(), response.body());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private Response send(String method, String path, String token, String json) {
        return send(method, path, token, json, null, null);
    }

    private Response send(String method, String path, String token, String json, String header, String headerValue) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (header != null) {
            request.header(header, headerValue);
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        application.close();
    }
}
