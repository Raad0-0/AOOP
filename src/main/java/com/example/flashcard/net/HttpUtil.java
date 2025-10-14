package com.example.flashcard.net;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;

public final class HttpUtil {
    private HttpUtil() {}
    public static HttpClient client() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }
    public static HttpRequest.Builder req(String method, String url, String token) {
        var b = HttpRequest.newBuilder().uri(URI.create(url)).header("Accept","application/json");
        if (token != null && !token.isBlank()) b.header("Authorization","Bearer " + token);
        switch (method) {
            case "GET","DELETE" -> { return b.method(method, HttpRequest.BodyPublishers.noBody()); }
            default -> { return b; }
        }
    }
}
