package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.json.JSONObject;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class CustomizeFlashcardController {

    @FXML private TextArea questionArea;
    @FXML private TextField questionImageField;
    @FXML private TextArea answerArea;
    @FXML private TextField answerImageField;
    @FXML private ComboBox<String> audienceBox;
    @FXML private ToggleButton shareToggle; // reserved for future use
    @FXML private Button saveButton;

    // Context
    private Integer editingFlashcardId = null;
    private Integer selectedDeckId = null; // set by caller if a deck is chosen

    // Called by the opener when editing an existing card
    public void setEditingFlashcard(JSONObject card) {
        this.editingFlashcardId = card.optInt("flashcard_id");
        questionArea.setText(card.optString("question", ""));
        questionImageField.setText(nullToEmpty(card.opt("question_media_url")));
        answerArea.setText(card.optString("answer", ""));
        answerImageField.setText(nullToEmpty(card.opt("answer_media_url")));
        String audience = card.optString("audience", "general_users");
        audienceBox.getSelectionModel().select(audience.equals("kids") ? "Kids" : "Students");
        this.selectedDeckId = card.isNull("deck_id") ? null : card.optInt("deck_id");
    }

    // Called by the opener when creating a card under a specific deck
    public void setSelectedDeckId(Integer deckId) {
        this.selectedDeckId = deckId;
    }

    @FXML
    private void initialize() {
        if (audienceBox.getItems().isEmpty()) {
            audienceBox.getItems().addAll("Kids", "Students");
        }
        // Default to Students => 'general_users'
        audienceBox.getSelectionModel().select("Students");

        // Java 17-compatible handlers
        saveButton.setOnAction(this::onSave);
    }

    // FXML onAction handler
    @FXML
    private void onCancel(javafx.event.ActionEvent event) {
        navigateBack();
    }

    // FXML onAction or programmatic
    @FXML
    private void onSave(javafx.event.ActionEvent event) {
        doSave();
    }

    private void doSave() {
        String question = questionArea.getText() == null ? "" : questionArea.getText().trim();
        String answer = answerArea.getText() == null ? "" : answerArea.getText().trim();

        if (question.isEmpty() || answer.isEmpty()) {
            showError("Question and Answer are required");
            return;
        }

        String audienceUi = audienceBox.getValue();
        String audience = "Students".equals(audienceUi) ? "general_users" : "kids";

        var body = new JSONObject();
        if (selectedDeckId != null) body.put("deck_id", selectedDeckId);
        body.put("audience", audience);
        body.put("question", question);
        body.put("question_media_url", nullableField(questionImageField));
        body.put("answer", answer);
        body.put("answer_media_url", nullableField(answerImageField));
        body.put("subject", JSONObject.NULL); // optional, wire up if subject UI added

        try {
            HttpResponse<String> resp;
            if (editingFlashcardId == null) {
                var req = ApiClient.postAuthJson("/flashcards", body.toString());
                resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 201) {
                    navigateBack();
                } else {
                    handleError(resp);
                }
            } else {
                var req = ApiClient.putAuthJson("/flashcards/" + editingFlashcardId, body.toString());
                resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    navigateBack();
                } else {
                    handleError(resp);
                }
            }
        } catch (Exception e) {
            showError("Network error: " + e.getMessage());
        }
    }

    // Optional delete action; wire to a Delete button if present
    @FXML
    public void onDelete(javafx.event.ActionEvent event) {
        if (editingFlashcardId == null) {
            showError("No flashcard to delete");
            return;
        }
        var confirm = new Alert(Alert.AlertType.CONFIRMATION, "Delete this flashcard?", ButtonType.YES, ButtonType.NO);
        var result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.YES) return;

        try {
            var req = ApiClient.deleteAuth("/flashcards/" + editingFlashcardId);
            var resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 204) {
                navigateBack();
            } else {
                handleError(resp);
            }
        } catch (Exception e) {
            showError("Network error: " + e.getMessage());
        }
    }

    private Object nullableField(TextField field) {
        if (field == null) return JSONObject.NULL;
        var t = field.getText();
        if (t == null || t.trim().isEmpty()) return JSONObject.NULL;
        return t.trim();
    }

    private String nullToEmpty(Object v) {
        if (v == null || v == JSONObject.NULL) return "";
        return String.valueOf(v);
    }

    private void handleError(HttpResponse<String> resp) {
        String msg = "Error " + resp.statusCode();
        try {
            var json = new JSONObject(resp.body());
            msg = json.optString("error", msg);
        } catch (Exception ignored) {}
        showError(msg);
    }

    private void showError(String msg) {
        var alert = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
        alert.showAndWait();
    }

    private void navigateBack() {
        var user = Session.getInstance().getUser();
        String role = user != null ? user.optString("role", "Student") : "Student";
        String target = switch (role) {
            case "Kid" -> SceneNavigator.KID_FLASHCARD;
            case "Guardian" -> SceneNavigator.GUARDIAN_DASHBOARD;
            default -> SceneNavigator.FLASHDECK;
        };
        SceneNavigator.switchScene(saveButton, target, "Flashcards");
    }
}
