package com.example.flashcard;

import com.example.flashcard.model.QuizQuestion;
import com.example.flashcard.model.dto.QuizQuestionCreate;
import com.example.flashcard.model.dto.QuizQuestionUpdate;
import com.example.flashcard.service.QuizQuestionService;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class QuizzesFormController {
    @FXML private TextArea questionField;
    @FXML private TextField qMediaField;

    @FXML private TextField choicesField;          // comma-separated options
    @FXML private ComboBox<Integer> correctIndexField; // 0-based index into choices

    private String quizId;
    private QuizQuestion existing;
    private QuizQuestionService service;

    public void setServices(QuizQuestionService service) { this.service = service; }

    public void setContext(String quizId, QuizQuestion existing) {
        this.quizId = quizId;
        this.existing = existing;

        if (existing != null) {
            questionField.setText(existing.getQuestion());
            qMediaField.setText(existing.getQuestionMediaUrl());

            if (existing.getChoices() != null && !existing.getChoices().isEmpty()) {
                choicesField.setText(String.join(",", existing.getChoices()));
                correctIndexField.getItems().setAll(range(existing.getChoices().size()));
                if (existing.getCorrectIndex() != null) {
                    correctIndexField.getSelectionModel().select(existing.getCorrectIndex());
                }
            }
        }

        choicesField.textProperty().addListener((obs, ov, nv) -> {
            List<String> opts = parseChoices(nv);
            correctIndexField.getItems().setAll(range(opts.size()));
            if (opts.isEmpty()) correctIndexField.getSelectionModel().clearSelection();
            else if (correctIndexField.getSelectionModel().isEmpty()) correctIndexField.getSelectionModel().select(0);
        });
    }

    // Valid when prompt present AND choices count 2..8 AND index within range
    public BooleanBinding validProperty() {
        var promptOk = questionField.textProperty().isEmpty().not().or(qMediaField.textProperty().isEmpty().not());
        var hasChoices = choicesField.textProperty().isEmpty().not();
        return promptOk.and(hasChoices);
    }

    public QuizQuestion submitAndReturn() {
        try {
            String qText = ns(questionField.getText());
            String qMedia = ns(qMediaField.getText());
            List<String> choices = parseChoices(choicesField == null ? null : choicesField.getText());
            Integer idx = (correctIndexField == null) ? null : correctIndexField.getSelectionModel().getSelectedItem();

            boolean hasPrompt = (qText != null) || (qMedia != null);
            if (!hasPrompt) throw new IllegalArgumentException("Question or Question media is required");

            if (choices.size() < 2 || choices.size() > 8) {
                throw new IllegalArgumentException("Provide 2 to 8 choices");
            }
            if (idx == null) idx = 0; // default to first option
            if (idx < 0 || idx >= choices.size()) {
                throw new IllegalArgumentException("Correct index must be between 0 and " + (choices.size() - 1));
            }

            if (existing == null) {
                QuizQuestionCreate dto = new QuizQuestionCreate(qText, qMedia, choices, idx);
                return service.createStr(quizId, dto);
            } else {
                // On update: null leaves, non-empty list replaces. (Clearing to 0 choices is not allowed by schema.)
                QuizQuestionUpdate dto = new QuizQuestionUpdate(
                        qText, qMedia,
                        (choicesField == null ? null : choices),
                        (correctIndexField == null ? null : idx)
                );
                return service.updateStr(existing.getId(), dto);
            }
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    // Helpers
    private String ns(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }

    private static List<Integer> range(int n) {
        List<Integer> out = new ArrayList<>(Math.max(n, 0));
        for (int i = 0; i < n; i++) out.add(i);
        return out;
    }

    private static List<String> parseChoices(String raw) {
        if (raw == null) return List.of();
        String t = raw.trim();
        if (t.isEmpty()) return List.of();
        return Arrays.stream(t.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
