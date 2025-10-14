package com.example.flashcard.model.dto;

import java.util.List;

public record QuizQuestionUpdate(
        String question,
        String questionMediaUrl,
        List<String> choices,
        Integer correctIndex
) {}
