package com.example.flashcard.model.dto;

public record FlashcardUpdate(
        String term,
        String definition,
        String questionMediaUrl,
        String answerMediaUrl
) {
    public static FlashcardUpdate textOnly(String term, String definition) {
        return new FlashcardUpdate(term, definition, null, null);
    }
    public static FlashcardUpdate mediaOnly(String questionUrlOrNull, String answerUrlOrNull) {
        return new FlashcardUpdate(null, null, questionUrlOrNull, answerUrlOrNull);
    }
}
