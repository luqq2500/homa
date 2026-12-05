package com.homa.testsupport;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** A local HTTP server that answers each path as the test says and remembers what it was sent. */
public final class StubGateway implements AutoCloseable {

    public record Received(String path, String authorization, String body) {}

    public record Reply(int status, String body) {}

    private record Answer(int status, String body) {}

    private final HttpServer server;
    private final Map<String, Function<String, Answer>> answers = new java.util.concurrent.ConcurrentHashMap<>();
    private final List<Received> received = new ArrayList<>();

    public StubGateway() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = exchange.getRequestURI().getPath();
            synchronized (received) {
                received.add(new Received(path, exchange.getRequestHeaders().getFirst("Authorization"), body));
            }
            Answer answer = answers.getOrDefault(path, request -> new Answer(404, "{}")).apply(body);
            byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(answer.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    /** Every request to {@code path} gets this status and body. */
    public StubGateway answers(String path, int status, String body) {
        answers.put(path, request -> new Answer(status, body));
        return this;
    }

    /** Every request to {@code path} gets the status and body the function makes from the request's body. */
    public StubGateway repliesWith(String path, Function<String, Reply> replyToRequest) {
        answers.put(path, request -> {
            Reply reply = replyToRequest.apply(request);
            return new Answer(reply.status(), reply.body());
        });
        return this;
    }

    /** Every request to {@code path} gets a 200 whose body is made from the request's body. */
    public StubGateway answersWith(String path, Function<String, String> bodyOfRequest) {
        answers.put(path, request -> new Answer(200, bodyOfRequest.apply(request)));
        return this;
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<Received> received() {
        synchronized (received) {
            return List.copyOf(received);
        }
    }

    public void forgetReceived() {
        synchronized (received) {
            received.clear();
        }
    }

    public Received lastReceived() {
        List<Received> all = received();
        return all.get(all.size() - 1);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
