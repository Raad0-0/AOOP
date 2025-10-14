package com.example.flashcard.service.http;

import com.example.flashcard.model.Deck;
import com.example.flashcard.model.dto.DeckCreate;
import com.example.flashcard.model.dto.DeckUpdate;
import com.example.flashcard.service.DeckService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class HttpDeckService implements DeckService {

    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;
    private final Supplier<String> tokenSupplier;

    private String currentDeckIdStr;

    public HttpDeckService(HttpClient http, ObjectMapper om, String baseUrl, Supplier<String> tokenSupplier) {
        this.http = http;
        this.om = om;
        this.baseUrl = baseUrl;
        this.tokenSupplier = tokenSupplier;
    }

    public void setCurrentDeckIdStr(String id) { this.currentDeckIdStr = id; }

    @Override
    public List<Deck> listByOwner(java.util.UUID ownerId) throws Exception {
        return listMine();
    }


    @Override
    public List<Deck> listMine() throws Exception {
        var req = authJsonGet(baseUrl + "/decks").GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return raw.stream().map(this::toDeck).collect(Collectors.toList());
    }
    //browse all
    @Override
    public List<Deck> listPublicGeneral() throws Exception {
        var req = authJsonGet(baseUrl + "/decks/public?audience=general_users").GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<Deck> out = new ArrayList<>();
        for (var m : raw) out.add(toDeck(m));
        return out;
    }


    @Override
    public Deck create(DeckCreate dto) throws Exception {
        String body = om.writeValueAsString(Map.of(
                "name", dto.name(),
                "description", dto.description(),
                "audience", dto.audience() == null ? "general_users" : dto.audience()
        ));
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/decks"))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + tokenSupplier.get())
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toDeck(raw);
    }

    @Override
    public Deck update(java.util.UUID ignoredDeckId, DeckUpdate dto) throws Exception {
        if (currentDeckIdStr == null) throw new IllegalStateException("Deck id is not set");

        String body = om.writeValueAsString(Map.of(
                "name", dto.name(),
                "description", dto.description(),
                "audience", dto.audience() == null ? "general_users" : dto.audience()
        ));
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/decks/" + currentDeckIdStr))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + tokenSupplier.get())
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body))
                .build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toDeck(raw);
    }

    @Override
    public void delete(java.util.UUID deckId) throws Exception {
        if (currentDeckIdStr == null) throw new IllegalStateException("Deck id is not set");
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/decks/" + currentDeckIdStr))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + tokenSupplier.get())
                .DELETE().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
    }

    private Deck toDeck(Map<String,Object> m) {
        Deck d = new Deck();
        Object id = m.get("id");
        if (id != null) d.setId(String.valueOf(id));
        d.setName(asString(m.get("name")));
        d.setDescription(asString(m.get("description")));
        d.setAudience(asString(m.get("audience")));
        d.setCardCount(asInt(m.get("cardCount"), asInt(m.get("card_count"), 0)));
        String updated = asString(m.get("updatedAt"));
        if (updated == null) updated = asString(m.get("updated_at"));
        if (updated != null) try { d.setUpdatedAt(java.time.Instant.parse(updated)); } catch (Exception ignore) {}
        return d;
    }

    private String asString(Object o) { return o == null ? null : String.valueOf(o); }
    private int asInt(Object o, int def) { try { return o == null ? def : Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }

    private void handleErrors(HttpResponse<String> resp) throws Exception {
        int sc = resp.statusCode();
        if (sc >= 200 && sc < 300) return;
        String body = resp.body();
        String msg = "HTTP " + sc + ": " + (body == null ? "" : body.substring(0, Math.min(200, body.length())));
        if (sc == 401 || sc == 403) throw new SecurityException(msg);
        throw new RuntimeException(msg);
    }

    private HttpRequest.Builder authJsonGet(String url) {
        String tk = tokenSupplier.get();
        if (tk == null || tk.isBlank()) throw new SecurityException("Missing token");
        return HttpRequest.newBuilder()
                .uri(java.net.URI.create(url))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + tk)
                .header("Cache-Control", "no-cache"); // client hint
    }
}
