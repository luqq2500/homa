package com.homa.provider.infra.transport.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Posts JSON to one of Homa's external-service gateways and reads JSON back. The gateway is a small service in front of
 * the vendor, so the vendor can change without Homa changing. It fails loudly when it is not configured, so a missing
 * setting is found at the first call.
 */
final class GatewayHttp {

    private final String name;
    private final String baseUrl;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    GatewayHttp(String name, String baseUrl, String apiKey) {
        this.name = name;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    <T> T post(String path, Object body, Class<T> responseType) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("The " + name + " is not configured");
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
        } catch (IOException e) {
            throw new GatewayFailure("The " + name + " could not be reached: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayFailure("The call to the " + name + " was interrupted", e);
        }
    }
}
