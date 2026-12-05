package com.homa.shared.gateway;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DateTimeException;
import java.time.Duration;
import java.util.function.Function;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Posts JSON to one of Homa's external-service gateways and reads JSON back. The gateway is a small service in front of
 * the vendor, so the vendor can change without Homa changing. It fails at the first call when it is not configured, so a
 * missing setting is found, not hidden.
 */
public final class GatewayHttp {

    private final String name;
    private final String baseUrl;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    public GatewayHttp(String name, String baseUrl, String apiKey) {
        this.name = name;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    /** Posts {@code body} and turns the JSON answer into {@code T}. An answer Homa cannot read is a gateway failure. */
    public <R, T> T post(String path, Object body, Class<R> responseType, Function<R, T> reading) {
        R response = post(path, body, responseType);
        try {
            return reading.apply(response);
        } catch (IllegalArgumentException | DateTimeException | NullPointerException e) {
            throw new GatewayFailure("The " + name + " answered something Homa cannot read at " + path, e);
        }
    }

    private <T> T post(String path, Object body, Class<T> responseType) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new GatewayFailure("The " + name + " is not configured");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new GatewayFailure("The " + name + " answered " + response.statusCode() + " to " + path);
            }
            return json.readValue(response.body(), responseType);
        } catch (JacksonException e) {
            throw new GatewayFailure("The " + name + " answered something Homa cannot read at " + path, e);
        } catch (IOException e) {
            throw new GatewayFailure("The " + name + " could not be reached: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayFailure("The call to the " + name + " was interrupted", e);
        }
    }
}
