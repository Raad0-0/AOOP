package com.example.flashcard.model.dto;

public record FlashcardCreate(
        String term,
        String definition,
        String questionMediaUrl,
        String answerMediaUrl
) {
    public static FlashcardCreate textOnly(String term, String definition) {
        return new FlashcardCreate(term, definition, null, null);
    }
    public static FlashcardCreate mediaOnly(String questionUrl, String answerUrl) {
        return new FlashcardCreate(null, null, questionUrl, answerUrl);
    }
}
