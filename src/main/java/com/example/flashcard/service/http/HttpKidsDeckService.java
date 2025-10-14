package com.example.flashcard.service.http;

import com.example.flashcard.model.Deck;
import com.example.flashcard.model.Flashcard;
import com.example.flashcard.service.DeckService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Kids decks browser (audience='kids') + read-only flashcards loader.
 * Server mount: app.use("/kids", require("./routes/kids-decks"))
 * Final URLs:
 *   - GET /kids/decks/public
 *   - GET /kids/decks/{deckId}/flashcards/public
 */
public final class HttpKidsDeckService implements DeckService {
    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;
    private final Supplier<String> tokenSupplier;

    public HttpKidsDeckService(HttpClient http, ObjectMapper om, String baseUrl, Supplier<String> tokenSupplier) {
        this.http = http;
        this.om = om;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length()-1) : baseUrl;
        this.tokenSupplier = tokenSupplier;
    }

    /* -------- DeckService (we only implement read) -------- */
    @Override
    public List<Deck> listByOwner(UUID ownerId) throws Exception {
        return listPublicKids(); // for Kids Library, owner isn't relevant
    }

    @Override
    public List<Deck> listMine() throws Exception {
        return listPublicKids();
    }

    /* -------- Kids decks: public browse -------- */
    public List<Deck> listPublicKids() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/kids/decks/public"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + requireToken())
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return raw.stream().map(this::toDeck).collect(Collectors.toList());
    }

    /* -------- Kids flashcards: public read -------- */
    public List<Flashcard> listByDeckKidsPublicStr(String deckId) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/kids/decks/" + deckId + "/flashcards/public"))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + requireToken())
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<Flashcard> out = new ArrayList<>(raw.size());
        for (Map<String,Object> m : raw) out.add(toCard(m));
        return out;
    }

    /* -------- Mappers -------- */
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
        if (updated != null) try { d.setUpdatedAt(Instant.parse(updated)); } catch (Exception ignore) {}
        return d;
    }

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
        if (updated != null) try { c.setUpdatedAt(Instant.parse(updated)); } catch (Exception ignore) {}
        return c;
    }

    @Override
    public com.example.flashcard.model.Deck create(com.example.flashcard.model.dto.DeckCreate dto) {
        throw new UnsupportedOperationException("Kids service is read-only");
    }

    @Override
    public com.example.flashcard.model.Deck update(java.util.UUID deckId, com.example.flashcard.model.dto.DeckUpdate dto) {
        throw new UnsupportedOperationException("Kids service is read-only");
    }

    @Override
    public void delete(java.util.UUID deckId) {
        throw new UnsupportedOperationException("Kids service is read-only");
    }

    @Override
    public java.util.List<com.example.flashcard.model.Deck> listPublicGeneral() throws Exception {
        // Not applicable for kids; return empty or delegate to a general service if ever used
        return java.util.List.of();
    }


    /* -------- Utils -------- */
    private String asString(Object o) { return o == null ? null : String.valueOf(o); }

    private String requireToken() {
        String t = tokenSupplier.get();
        if (t == null || t.isBlank()) throw new SecurityException("Missing auth token");
        return t;
    }

    private int asInt(Object o, int def) {
        try { return o == null ? def : Integer.parseInt(String.valueOf(o)); }
        catch (Exception e) { return def; }
    }

    private void handleErrors(HttpResponse<String> resp) throws Exception {
        int sc = resp.statusCode();
        if (sc >= 200 && sc < 300) return;
        String body = resp.body();
        String msg = "HTTP " + sc + ": " + (body == null ? "" : body.substring(0, Math.min(200, body.length())));
        if (sc == 401 || sc == 403) throw new SecurityException(msg);
        throw new RuntimeException(msg);
    }
}
