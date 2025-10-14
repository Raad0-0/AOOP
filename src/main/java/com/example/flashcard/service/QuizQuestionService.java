package com.example.flashcard.service;

import com.example.flashcard.model.QuizQuestion;
import com.example.flashcard.model.dto.QuizQuestionCreate;
import com.example.flashcard.model.dto.QuizQuestionUpdate;

import java.util.List;

public interface QuizQuestionService {

    List<QuizQuestion> listByQuizStr(String quizId) throws Exception;
    QuizQuestion createStr(String quizId, QuizQuestionCreate dto) throws Exception;
    QuizQuestion updateStr(String questionId, QuizQuestionUpdate dto) throws Exception;
    void deleteStr(String questionId) throws Exception;

    default List<QuizQuestion> listByQuizStrShuffled(String quizId) throws Exception {
        return listByQuizStr(quizId);
    }
}
