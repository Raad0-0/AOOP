package com.example.flashcard;

import com.example.flashcard.model.Deck;
import com.example.flashcard.model.dto.DeckCreate;
import com.example.flashcard.model.dto.DeckUpdate;
import com.example.flashcard.service.DeckService;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

public final class DeckFormController {
    @FXML private TextField nameField;
    @FXML private TextArea descField;
    @FXML private ChoiceBox<String> audienceBox;

    private DeckService deckService;
    private Deck existing;

    public void setDeckService(DeckService deckService) { this.deckService = deckService; }
    public void setExisting(Deck existing) {
        this.existing = existing;
        if (existing != null) {
            nameField.setText(existing.getName());
            descField.setText(existing.getDescription());
            audienceBox.setValue(existing.getAudience() == null ? "general_users" : existing.getAudience());
        }
    }

    @FXML
    private void initialize() {
        audienceBox.getItems().setAll("general_users", "kids");
        audienceBox.setValue("general_users");
    }

    public BooleanBinding validProperty() {
        return nameField.textProperty().isEmpty().not();
    }

    public Deck submitAndReturn() {
        try {
            if (existing == null) {
                DeckCreate dto = new DeckCreate(nameField.getText().trim(), ns(descField.getText()), audienceBox.getValue());
                return deckService.create(dto);
            } else {
                if (deckService instanceof com.example.flashcard.service.http.HttpDeckService h) {
                    h.setCurrentDeckIdStr(existing.getId());
                }
                DeckUpdate dto = new DeckUpdate(nameField.getText().trim(), ns(descField.getText()), audienceBox.getValue());
                return deckService.update(null, dto);
            }
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private String ns(String s) { return s == null ? "" : s.trim(); }
}
