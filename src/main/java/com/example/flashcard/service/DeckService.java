package com.example.flashcard.service;

import com.example.flashcard.model.Deck;
import com.example.flashcard.model.dto.DeckCreate;
import com.example.flashcard.model.dto.DeckUpdate;

import java.util.List;
import java.util.UUID;

public interface DeckService {
    List<Deck> listByOwner(UUID ownerId) throws Exception;   // optional, backend scopes by JWT
    List<Deck> listMine() throws Exception;                  // GET /decks
    Deck create(DeckCreate dto) throws Exception;            // POST /decks
    Deck update(UUID deckId, DeckUpdate dto) throws Exception; // PATCH /decks/:id
    void delete(UUID deckId) throws Exception;               // DELETE /decks/:id

    default List<Deck> listPublicGeneral() throws Exception { throw new UnsupportedOperationException(); }
}
