package com.example.flashcard.service.http;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

public final class HttpMessagingService {
    private final java.net.http.HttpClient http;
    private final com.fasterxml.jackson.databind.ObjectMapper om;
    private final String baseUrl;
    private final java.util.function.Supplier<String> tokenSupplier;

    public HttpMessagingService(java.net.http.HttpClient http, com.fasterxml.jackson.databind.ObjectMapper om, String baseUrl, java.util.function.Supplier<String> tokenSupplier) {
        this.http = http; this.om = om;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length()-1) : baseUrl;
        this.tokenSupplier = tokenSupplier;
    }

    public java.util.List<java.util.Map<String,Object>> searchUsersByEmail(String q) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/users/search-email?q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8)))
                .header("Accept","application/json").header("Authorization","Bearer " + token()).GET().build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        ensureOk(resp);
        return om.readValue(resp.body(), new com.fasterxml.jackson.core.type.TypeReference<>() {});
    }

    public int openOrCreateOneToOne(int peerId) throws Exception {
        var body = om.writeValueAsString(java.util.Map.of("peerId", peerId));
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/conversations/one-to-one"))
                .header("Accept","application/json").header("Content-Type","application/json")
                .header("Authorization","Bearer " + token())
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        ensureOk(resp);
        var m = om.readValue(resp.body(), new com.fasterxml.jackson.core.type.TypeReference<java.util.Map<String,Object>>(){});
        return Integer.parseInt(String.valueOf(m.get("id")));
    }

    public java.util.List<java.util.Map<String,Object>> listConversations() throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/conversations"))
                .header("Accept","application/json").header("Authorization","Bearer " + token()).GET().build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        ensureOk(resp);
        return om.readValue(resp.body(), new com.fasterxml.jackson.core.type.TypeReference<>() {});
    }

    public java.util.List<java.util.Map<String,Object>> listMessages(int convId, String afterIso, int limit) throws Exception {
        String qs = "?limit=" + limit + (afterIso != null ? "&after=" + afterIso : "");
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/conversations/" + convId + "/messages" + qs))
                .header("Accept","application/json").header("Authorization","Bearer " + token()).GET().build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        ensureOk(resp);
        return om.readValue(resp.body(), new com.fasterxml.jackson.core.type.TypeReference<>() {});
    }

    public java.util.Map<String,Object> sendMessage(int convId, String text) throws Exception {
        var body = om.writeValueAsString(java.util.Map.of("text", text));
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/conversations/" + convId + "/messages"))
                .header("Accept","application/json").header("Content-Type","application/json")
                .header("Authorization","Bearer " + token())
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        ensureOk(resp);
        return om.readValue(resp.body(), new com.fasterxml.jackson.core.type.TypeReference<>() {});
    }

    public void markRead(int convId) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/messages/conversations/" + convId + "/read"))
                .header("Accept","application/json").header("Authorization","Bearer " + token())
                .POST(java.net.http.HttpRequest.BodyPublishers.noBody()).build();
        http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
    }

    // Alias for older controller code
    public List<Map<String,Object>> searchUsers(String q) throws Exception {
        return searchUsersByEmail(q);
    }


    private void ensureOk(java.net.http.HttpResponse<String> r) throws Exception {
        int s = r.statusCode();
        if (s >= 200 && s < 300) return;
        if (s == 401 || s == 403) throw new SecurityException(r.body());
        throw new RuntimeException("HTTP " + s + ": " + r.body());
    }
    private String token() {
        String t = tokenSupplier.get();
        if (t == null || t.isBlank()) throw new SecurityException("Missing token");
        return t;
    }
}
