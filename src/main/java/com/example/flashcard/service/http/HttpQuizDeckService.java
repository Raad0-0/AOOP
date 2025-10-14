package com.example.flashcard.service.http;

import com.example.flashcard.model.QuizDeck;
import com.example.flashcard.model.dto.QuizDeckCreate;
import com.example.flashcard.model.dto.QuizDeckUpdate;
import com.example.flashcard.service.QuizDeckService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.function.Supplier;

public final class HttpQuizDeckService implements QuizDeckService {
    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;
    private final Supplier<String> tokenSupplier;
    private String currentQuizIdStr;

    public HttpQuizDeckService(HttpClient http, ObjectMapper om, String baseUrl, Supplier<String> tokenSupplier) {
        this.http = http; this.om = om; this.baseUrl = baseUrl; this.tokenSupplier = tokenSupplier;
    }

    @Override public void setCurrentQuizIdStr(String idStr) { this.currentQuizIdStr = idStr; }

    @Override
    public List<QuizDeck> listMine() throws Exception {
        var req = authJson(baseUrl + "/quizzes").GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<QuizDeck> out = new ArrayList<>();
        for (var m : raw) out.add(toDeck(m));
        return out;
    }

    @Override
    public List<QuizDeck> listAll() throws Exception {
        var req = authJson(baseUrl + "/quizzes/all").GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<QuizDeck> out = new ArrayList<>();
        for (var m : raw) out.add(toDeck(m));
        return out;
    }


    @Override
    public QuizDeck create(QuizDeckCreate dto) throws Exception {
        String body = om.writeValueAsString(Map.of(
                "title", dto.title(),
                "description", dto.description() == null ? "" : dto.description()
        ));
        var req = authJson(baseUrl + "/quizzes")
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toDeck(raw);
    }

    @Override
    public QuizDeck update(java.util.UUID ignored, QuizDeckUpdate dto) throws Exception {
        if (currentQuizIdStr == null) throw new IllegalStateException("Quiz id is not set");
        String body = om.writeValueAsString(Map.of(
                "title", dto.title(),
                "description", dto.description()
        ));
        var req = authJson(baseUrl + "/quizzes/" + currentQuizIdStr)
                .header("Content-Type","application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toDeck(raw);
    }

    @Override
    public void delete(java.util.UUID ignored) throws Exception {
        if (currentQuizIdStr == null) throw new IllegalStateException("Quiz id is not set");
        var req = authJson(baseUrl + "/quizzes/" + currentQuizIdStr)
                .DELETE().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
    }

    private QuizDeck toDeck(Map<String,Object> m) {
        QuizDeck d = new QuizDeck();
        Object id = m.getOrDefault("id", m.get("quiz_id"));
        if (id != null) d.setId(String.valueOf(id));
        d.setTitle(asString(m.get("title")));
        d.setDescription(asString(m.get("description")));
        d.setQuestionCount(asInt(m.get("questionCount"), 0));
        String updated = asString(m.get("updatedAt"));
        if (updated != null) try { d.setUpdatedAt(java.time.Instant.parse(updated)); } catch (Exception ignore) {}
        return d;
    }

    private static String asString(Object o) { return o == null ? null : String.valueOf(o); }
    private static int asInt(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private static void handleErrors(HttpResponse<String> resp) throws Exception {
        int s = resp.statusCode();
        if (s >= 200 && s < 300) return;
        if (s == 401 || s == 403) throw new SecurityException(resp.body());
        throw new RuntimeException("HTTP " + s + ": " + resp.body());
    }

    private HttpRequest.Builder authJson(String url) {
        String tk = tokenSupplier.get();
        if (tk == null || tk.isBlank()) throw new SecurityException("Missing token");
        return HttpRequest.newBuilder()
                .uri(java.net.URI.create(url))
                .header("Accept","application/json")
                .header("Authorization","Bearer " + tk)
                .header("Cache-Control","no-cache");
    }
}
