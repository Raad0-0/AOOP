package com.example.flashcard.service.http;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.model.dto.FlashcardCreate;
import com.example.flashcard.model.dto.FlashcardUpdate;
import com.example.flashcard.service.FlashcardService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

public final class HttpFlashcardService implements FlashcardService {
    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;
    private final Supplier<String> tokenSupplier;

    public HttpFlashcardService(HttpClient http, ObjectMapper om, String baseUrl, Supplier<String> tokenSupplier) {
        this.http = http;
        this.om = om;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length()-1) : baseUrl;
        this.tokenSupplier = tokenSupplier;
    }

    /* ---------- Public read for general_users decks ---------- */
    public List<Flashcard> listByDeckPublicStr(String deckId) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/decks/" + deckId + "/flashcards/public"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + requireToken())
                .GET().build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String, Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<Flashcard> out = new ArrayList<>(raw.size());
        for (Map<String, Object> m : raw) out.add(toCard(m));
        return out;
    }

    /* ---------- Owner-scoped methods ---------- */
    @Override
    public List<Flashcard> listByDeck(UUID deckId) throws Exception {
        return listByDeckStr(String.valueOf(deckId));
    }

    @Override
    public List<Flashcard> listByDeckStr(String deckId) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/decks/" + deckId + "/flashcards"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + requireToken())
                .GET().build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String, Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<Flashcard> out = new ArrayList<>(raw.size());
        for (Map<String,Object> m : raw) out.add(toCard(m));
        return out;
    }

    @Override
    public Flashcard create(UUID deckId, FlashcardCreate dto) throws Exception {
        return createStr(String.valueOf(deckId), dto);
    }

    @Override
    public Flashcard createStr(String deckId, FlashcardCreate dto) throws Exception {
        Map<String,Object> body = new LinkedHashMap<>();
        putIfNotBlank(body, "question", dto.term());
        putIfNotBlank(body, "answer", dto.definition());
        putIfNotBlank(body, "questionMediaUrl", dto.questionMediaUrl());
        putIfNotBlank(body, "answerMediaUrl", dto.answerMediaUrl());

        var req = java.net.http.HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/decks/" + deckId + "/flashcards"))
                .header("Accept","application/json")
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + requireToken())
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(om.writeValueAsString(body))).build();
        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toCard(raw);
    }

    @Override
    public Flashcard update(UUID cardId, FlashcardUpdate dto) throws Exception {
        return updateStr(String.valueOf(cardId), dto);
    }

    @Override
    public Flashcard updateStr(String cardId, FlashcardUpdate dto) throws Exception {
        Map<String,Object> body = new LinkedHashMap<>();

        // Text: include only if present (null clears, omit leaves unchanged)
        putIfPresentText(body, "question", dto.term());
        putIfPresentText(body, "answer", dto.definition());

        // Media: include key when provided; null clears
        if (dto.questionMediaUrl() != null) putForMedia(body, "questionMediaUrl", dto.questionMediaUrl());
        if (dto.answerMediaUrl() != null)   putForMedia(body, "answerMediaUrl", dto.answerMediaUrl());

        var req = java.net.http.HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/flashcards/" + cardId))
                .header("Accept","application/json")
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + requireToken())
                .method("PATCH", java.net.http.HttpRequest.BodyPublishers.ofString(om.writeValueAsString(body))).build();

        var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toCard(raw);
    }

    @Override
    public void delete(UUID cardId) throws Exception {
        deleteStr(String.valueOf(cardId));
    }

    @Override
    public void deleteStr(String cardId) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/flashcards/" + cardId))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + requireToken())
                .DELETE().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
    }

    /* ---------- Mapping helpers ---------- */

    private Flashcard toCard(Map<String,Object> m) {
        Flashcard c = new Flashcard();
        Object idVal = m.get("id"); if (idVal == null) idVal = m.get("flashcard_id");
        if (idVal != null) c.setId(String.valueOf(idVal));
        Object deckVal = m.get("deckId"); if (deckVal == null) deckVal = m.get("deck_id");
        if (deckVal != null) c.setDeckId(String.valueOf(deckVal));

        c.setTerm(asString(m.get("question")));
        c.setDefinition(asString(m.get("answer")));
        c.setQuestionMediaUrl(asString(m.get("questionMediaUrl")));
        c.setAnswerMediaUrl(asString(m.get("answerMediaUrl")));
        c.setAudience(asString(m.get("audience")));

        String updated = asString(m.get("updatedAt"));
        if (updated == null) updated = asString(m.get("updated_at"));
        if (updated != null) {
            try { c.setUpdatedAt(Instant.parse(updated)); } catch (Exception ignore) {}
        }
        return c;
    }

    private String asString(Object o) { return o == null ? null : String.valueOf(o); }

    private void putIfNotBlank(Map<String,Object> map, String key, String value) {
        if (value != null && !value.trim().isEmpty()) map.put(key, value.trim());
    }

    // Include only when present in DTO (null => clear; omit => unchanged)
    private void putIfPresentText(Map<String,Object> map, String key, String valueOrNull) {
        if (valueOrNull != null) map.put(key, valueOrNull.isBlank() ? null : valueOrNull.trim());
    }

    // For media fields (always include when method called; null clears)
    private void putForMedia(Map<String,Object> map, String key, String valueMaybeNull) {
        if (valueMaybeNull == null) {
            map.put(key, null);
        } else {
            String v = valueMaybeNull.trim();
            map.put(key, v.isEmpty() ? null : v);
        }
    }

    private String requireToken() {
        String t = tokenSupplier.get();
        if (t == null || t.isBlank()) throw new SecurityException("Missing auth token");
        return t;
    }

    private void handleErrors(HttpResponse<String> resp) throws Exception {
        int sc = resp.statusCode();
        if (sc >= 200 && sc < 300) return;
        if (sc == 401 || sc == 403) throw new SecurityException(resp.body());
        throw new RuntimeException("HTTP " + sc + ": " + resp.body());
    }
}
