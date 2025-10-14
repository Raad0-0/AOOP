package com.example.flashcard.service;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.model.dto.FlashcardCreate;
import com.example.flashcard.model.dto.FlashcardUpdate;

import java.util.List;
import java.util.UUID;

public interface FlashcardService {
    List<Flashcard> listByDeck(UUID deckId) throws Exception;
    List<Flashcard> listByDeckStr(String deckId) throws Exception;
    Flashcard create(UUID deckId, FlashcardCreate dto) throws Exception;
    Flashcard createStr(String deckId, FlashcardCreate dto) throws Exception;
    Flashcard update(UUID cardId, FlashcardUpdate dto) throws Exception;
    Flashcard updateStr(String cardId, FlashcardUpdate dto) throws Exception;
    void delete(UUID cardId) throws Exception;
    void deleteStr(String cardId) throws Exception;
}
