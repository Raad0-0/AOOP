package com.example.flashcard.model;

import java.time.Instant;

public class Flashcard {
    private String id;
    private Integer idInt;
    private String deckId;
    private Integer deckIdInt;

    private String term;               // question text
    private String definition;         // answer text
    private String questionMediaUrl;   // optional
    private String answerMediaUrl;     // optional

    private String audience;           // "general_users" | "kids"
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getIdInt() { return idInt; }
    public void setIdInt(Integer idInt) { this.idInt = idInt; }
    public String getDeckId() { return deckId; }
    public void setDeckId(String deckId) { this.deckId = deckId; }
    public Integer getDeckIdInt() { return deckIdInt; }
    public void setDeckIdInt(Integer deckIdInt) { this.deckIdInt = deckIdInt; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getDefinition() { return definition; }
    public void setDefinition(String definition) { this.definition = definition; }
    public String getQuestionMediaUrl() { return questionMediaUrl; }
    public void setQuestionMediaUrl(String questionMediaUrl) { this.questionMediaUrl = questionMediaUrl; }
    public String getAnswerMediaUrl() { return answerMediaUrl; }
    public void setAnswerMediaUrl(String answerMediaUrl) { this.answerMediaUrl = answerMediaUrl; }
    public String getAudience() { return audience; }
    public void setAudience(String audience) { this.audience = audience; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getQuestion() { return getTerm(); }
    public void setQuestion(String v) { setTerm(v); }
    public String getAnswer() { return getDefinition(); }
    public void setAnswer(String v) { setDefinition(v); }

}
