package com.example.flashcard;

import com.example.flashcard.model.QuizDeck;
import com.example.flashcard.model.dto.QuizDeckCreate;
import com.example.flashcard.model.dto.QuizDeckUpdate;
import com.example.flashcard.service.QuizDeckService;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

public final class QuizDeckFormController {
    @FXML private TextField titleField;
    @FXML private TextArea descField;

    private QuizDeckService service;
    private QuizDeck existing;

    public void setService(QuizDeckService service) { this.service = service; }
    public void setExisting(QuizDeck existing) {
        this.existing = existing;
        if (existing != null) {
            titleField.setText(existing.getTitle());
            descField.setText(existing.getDescription());
        }
    }

    public BooleanBinding validProperty() {
        return titleField.textProperty().isEmpty().not();
    }

    public QuizDeck submitAndReturn() {
        try {
            if (existing == null) {
                return service.create(new QuizDeckCreate(ns(titleField.getText()), ns(descField.getText())));
            } else {
                if (service instanceof com.example.flashcard.service.http.HttpQuizDeckService h) {
                    h.setCurrentQuizIdStr(existing.getId());
                }
                return service.update(null, new QuizDeckUpdate(ns(titleField.getText()), ns(descField.getText())));
            }
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private String ns(String s) { return s == null ? "" : s.trim(); }
}
