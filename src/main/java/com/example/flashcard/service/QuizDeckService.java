package com.example.flashcard.service;

import com.example.flashcard.model.QuizDeck;
import com.example.flashcard.model.dto.QuizDeckCreate;
import com.example.flashcard.model.dto.QuizDeckUpdate;
import java.util.List;
import java.util.UUID;

public interface QuizDeckService {
    List<QuizDeck> listMine() throws Exception;      // authoring views
    default List<QuizDeck> listAll() throws Exception { return listMine(); } // override in HTTP impl
    QuizDeck create(QuizDeckCreate dto) throws Exception;
    QuizDeck update(UUID ignored, QuizDeckUpdate dto) throws Exception;
    void delete(UUID ignored) throws Exception;
    void setCurrentQuizIdStr(String idStr);
}
