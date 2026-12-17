package com.erp.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Tiny JSON-over-HTTP client for the integration tests (no 401-retry quirks, thread safe). */
public final class Api {
    public record Res(int status, JsonNode json) {
        public JsonNode get(String field) {
            return json.path(field);
        }

        public long id() {
            return json.path("id").asLong();
        }

        @Override
        public String toString() {
            return status + " " + json;
        }
    }

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper om = new ObjectMapper();
    private final String base;

    public Api(String base) {
        this.base = base;
    }

    public Res get(String path, String token) {
        return send("GET", path, token, null);
    }

    public Res post(String path, String token, Object body) {
        return send("POST", path, token, body);
    }

    public Res put(String path, String token, Object body) {
        return send("PUT", path, token, body);
    }

    private Res send(String method, String path, String token, Object body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(60));
            if (token != null) b.header("Authorization", "Bearer " + token);
            if (body != null) {
                b.header("Content-Type", "application/json");
                b.method(method, HttpRequest.BodyPublishers.ofString(om.writeValueAsString(body)));
            } else {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode json = r.body() == null || r.body().isBlank() ? om.nullNode() : om.readTree(r.body());
            return new Res(r.statusCode(), json);
        } catch (Exception e) {
            throw new RuntimeException(method + " " + path + " failed", e);
        }
    }
}
