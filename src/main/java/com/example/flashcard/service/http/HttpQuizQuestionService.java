package com.example.flashcard.service.http;

import com.example.flashcard.model.QuizQuestion;
import com.example.flashcard.model.dto.QuizQuestionCreate;
import com.example.flashcard.model.dto.QuizQuestionUpdate;
import com.example.flashcard.service.QuizQuestionService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.function.Supplier;

public final class HttpQuizQuestionService implements QuizQuestionService {
    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;
    private final Supplier<String> tokenSupplier;

    public HttpQuizQuestionService(HttpClient http, ObjectMapper om, String baseUrl, Supplier<String> tokenSupplier) {
        this.http = http; this.om = om; this.baseUrl = baseUrl; this.tokenSupplier = tokenSupplier;
    }

    @Override
    public List<QuizQuestion> listByQuizStr(String quizId) throws Exception {
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/quizzes/" + quizId + "/questions"))
                .header("Accept","application/json")
                .header("Authorization","Bearer " + tokenSupplier.get())
                .GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
        List<QuizQuestion> out = new ArrayList<>();
        for (var m : raw) out.add(toQ(m));
        return out;
    }

// any one can take quiz
public List<QuizQuestion> listByQuizForView(String quizId) throws Exception {
    var req = HttpRequest.newBuilder()
            .uri(java.net.URI.create(baseUrl + "/quizzes/" + quizId + "/questions/view"))
            .header("Accept","application/json")
            .header("Authorization","Bearer " + tokenSupplier.get())
            .GET().build();
    var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
    handleErrors(resp);
    List<Map<String,Object>> raw = om.readValue(resp.body(), new TypeReference<>() {});
    List<QuizQuestion> out = new ArrayList<>();
    for (var m : raw) out.add(toQ(m));
    return out;
}




    @Override
    public QuizQuestion createStr(String quizId, QuizQuestionCreate dto) throws Exception {
        Map<String,Object> bodyMap = new HashMap<>();
        if (nz(dto.question()) != null) bodyMap.put("question", dto.question().trim());
        if (nz(dto.questionMediaUrl()) != null) bodyMap.put("questionMediaUrl", dto.questionMediaUrl().trim());
        if (dto.choices() != null && !dto.choices().isEmpty()) bodyMap.put("choices", dto.choices());
        if (dto.correctIndex() != null) bodyMap.put("correct_index", dto.correctIndex());

        if (!hasPrompt(bodyMap) || !hasValidMcq(bodyMap)) {
            throw new IllegalArgumentException("Require prompt and choices (2..8) with valid correct_index");
        }

        String body = om.writeValueAsString(bodyMap);
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/quizzes/" + quizId + "/questions"))
                .header("Accept","application/json")
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + tokenSupplier.get())
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toQ(raw);
    }

    @Override
    public QuizQuestion updateStr(String questionId, QuizQuestionUpdate dto) throws Exception {
        Map<String,Object> bodyMap = new HashMap<>();
        if (nz(dto.question()) != null) bodyMap.put("question", dto.question().trim());
        if (nz(dto.questionMediaUrl()) != null) bodyMap.put("questionMediaUrl", dto.questionMediaUrl().trim());
        if (dto.choices() != null) bodyMap.put("choices", dto.choices()); // null => leave, [] => replace empty (server validates)
        if (dto.correctIndex() != null) bodyMap.put("correct_index", dto.correctIndex());

        String body = om.writeValueAsString(bodyMap);
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/quiz-questions/" + questionId))
                .header("Accept","application/json")
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + tokenSupplier.get())
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
        Map<String,Object> raw = om.readValue(resp.body(), new TypeReference<>() {});
        return toQ(raw);
    }

    @Override
    public void deleteStr(String questionId) throws Exception {
        var req = HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/quiz-questions/" + questionId))
                .header("Authorization","Bearer " + tokenSupplier.get())
                .DELETE().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        handleErrors(resp);
    }

    // Mapping helpers

    private QuizQuestion toQ(Map<String,Object> m) {
        QuizQuestion q = new QuizQuestion();
        Object id = coalesce(m.get("id"), m.get("question_id"));
        if (id != null) q.setId(String.valueOf(id));
        Object qid = coalesce(m.get("quizId"), m.get("quiz_id"));
        if (qid != null) q.setQuizId(String.valueOf(qid));

        q.setQuestion(asString(m.get("question")));
        q.setQuestionMediaUrl(asString(coalesce(m.get("questionMediaUrl"), m.get("question_media_url"))));

        Object ch = m.get("choices");
        if (ch instanceof List<?> list) {
            List<String> choices = new ArrayList<>();
            for (Object o : list) choices.add(String.valueOf(o));
            q.setChoices(choices);
        }

        Integer ci = asInt(coalesce(m.get("correctIndex"), m.get("correct_index")));
        q.setCorrectIndex(ci);

        String updated = asString(coalesce(m.get("updatedAt"), m.get("updated_at")));
        if (updated != null) {
            try { q.setUpdatedAt(java.time.Instant.parse(updated)); } catch (Exception ignore) {}
        }
        return q;
    }

    private static Object coalesce(Object a, Object b) { return a != null ? a : b; }
    private static String asString(Object o) { return o == null ? null : String.valueOf(o); }
    private static Integer asInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return null; }
    }
    private static String nz(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
    private static boolean hasPrompt(Map<String,Object> m) {
        String q = (String) m.get("question");
        String qm = (String) m.get("questionMediaUrl");
        return (q != null && !q.isBlank()) || (qm != null && !qm.isBlank());
    }
    @SuppressWarnings("unchecked")
    private static boolean hasValidMcq(Map<String,Object> m) {
        Object choicesObj = m.get("choices");
        Object idxObj = m.get("correct_index");
        if (!(choicesObj instanceof List<?>)) return false;
        List<?> list = (List<?>) choicesObj;
        if (list.size() < 2 || list.size() > 8) return false;
        if (!(idxObj instanceof Number)) return false;
        int idx = ((Number) idxObj).intValue();
        return idx >= 0 && idx < list.size();
    }
    private static void handleErrors(HttpResponse<String> resp) throws Exception {
        int s = resp.statusCode();
        if (s >= 200 && s < 300) return;
        if (s == 401 || s == 403) throw new SecurityException(resp.body());
        throw new RuntimeException("HTTP " + s + ": " + resp.body());
    }
}
