package com.example.flashcard.model.dto;

import java.util.List;

public record QuizQuestionCreate(
        String question,             // required if questionMediaUrl is null/blank
        String questionMediaUrl,     // required if question is null/blank
        List<String> choices,        // required: 2..8 non-empty strings
        Integer correctIndex         // required: 0-based, within choices size
) {}
