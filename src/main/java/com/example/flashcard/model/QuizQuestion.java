package com.example.flashcard.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuizQuestion {
    private String id;                 // question_id
    private String quizId;             // quiz_id
    private String question;
    private String questionMediaUrl;
    private List<String> choices;      // JSONB array (2..8 non-empty strings)
    private Integer correctIndex;      // 0-based index into choices
    private Instant updatedAt;

    // Getters/setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getQuizId() { return quizId; }
    public void setQuizId(String quizId) { this.quizId = quizId; }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public String getQuestionMediaUrl() { return questionMediaUrl; }
    public void setQuestionMediaUrl(String questionMediaUrl) { this.questionMediaUrl = questionMediaUrl; }

    public List<String> getChoices() { return choices; }
    public void setChoices(List<String> choices) { this.choices = choices; }

    public Integer getCorrectIndex() { return correctIndex; }
    public void setCorrectIndex(Integer correctIndex) { this.correctIndex = correctIndex; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    // Convenience
    public boolean isMultipleChoice() {
        return choices != null
                && correctIndex != null
                && correctIndex >= 0
                && correctIndex < choices.size()
                && choices.size() >= 2
                && choices.size() <= 8;
    }

    public List<String> getSafeChoices() {
        return choices == null ? Collections.emptyList() : new ArrayList<>(choices);
    }

    public String getCorrectChoiceText() {
        if (!isMultipleChoice()) return null;
        return choices.get(correctIndex);
    }
}
