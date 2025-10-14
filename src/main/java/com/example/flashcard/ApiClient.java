package com.example.flashcard;

import java.net.URI;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

public final class ApiClient {

    // Base origin (env override -> config.json could be added later)
    private static final String BASE = System.getenv().getOrDefault("API_BASE_URL", "http://localhost:3000");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .proxy(ProxySelector.of(null)) // avoid system proxies
            .build();

    private ApiClient() {}

    // Expose shared client + base url + token
    public static HttpClient http() { return HTTP; }
    public static String baseUrl() { return BASE; }
    public static String token() {
        String t = Session.getInstance() == null ? null : Session.getInstance().getToken();
        return t == null ? "" : t;
    }

    public static URI uri(String path) {
        if (path == null || path.isBlank()) throw new IllegalArgumentException("path is blank");
        if (!path.startsWith("/")) path = "/" + path;
        return URI.create(BASE + path);
    }

    // Base JSON builder (no auth)
    public static HttpRequest.Builder json(String path) {
        return HttpRequest.newBuilder()
                .uri(uri(path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
    }

    // Base JSON builder with Bearer token (safe if token missing)
    public static HttpRequest.Builder authJson(String path) {
        String t = token();
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(uri(path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
        if (!t.isEmpty()) b.header("Authorization", "Bearer " + t);
        else b.header("Authorization", ""); // keep header for servers that check presence
        return b;
    }

    // Convenience GET (no auth)
    public static HttpRequest getJson(String path) {
        return json(path).GET().build();
    }

    // Convenience GET (auth)
    public static HttpRequest getAuthJson(String path) {
        return authJson(path).GET().build();
    }

    // String-body POST (no auth)
    public static HttpRequest postJson(String path, String body) {
        return json(path)
                .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8))
                .build();
    }

    // String-body POST (auth)
    public static HttpRequest postAuthJson(String path, String body) {
        return authJson(path)
                .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8))
                .build();
    }

    // String-body PUT (auth)
    public static HttpRequest putAuthJson(String path, String body) {
        return authJson(path)
                .PUT(HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8))
                .build();
    }

    // String-body PATCH (auth)
    public static HttpRequest patchAuthJson(String path, String body) {
        return authJson(path)
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8))
                .build();
    }

    // DELETE (auth)
    public static HttpRequest deleteAuth(String path) {
        return authJson(path).DELETE().build();
    }

    // JSONObject overloads used by controllers
    public static HttpRequest postJsonAuth(String path, JSONObject body) {
        String s = body == null ? "{}" : body.toString();
        return postAuthJson(path, s);
    }

    public static HttpRequest putJsonAuth(String path, JSONObject body) {
        String s = body == null ? "{}" : body.toString();
        return putAuthJson(path, s);
    }

    public static HttpRequest patchJsonAuth(String path, JSONObject body) {
        String s = body == null ? "{}" : body.toString();
        return patchAuthJson(path, s);
    }
}
