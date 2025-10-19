package com.example.flashcard;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.model.dto.FlashcardCreate;
import com.example.flashcard.model.dto.FlashcardUpdate;
import com.example.flashcard.service.FlashcardService;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;

import java.io.File;

public final class FlashcardFormController {

    // Question side
    @FXML private TextArea questionTextArea;
    @FXML private TextField questionImageField;
    @FXML private ImageView qPreview;
    @FXML private Button qChooseBtn;
    @FXML private Button qClearBtn;

    // Answer side
    @FXML private TextArea answerTextArea;
    @FXML private TextField answerImageField;
    @FXML private ImageView aPreview;
    @FXML private Button aChooseBtn;
    @FXML private Button aClearBtn;

    // Errors
    @FXML private Label errorLabel;

    // Services/context
    private FlashcardService flashcardService;
    private String deckId;
    private Flashcard existing;
    private boolean qMediaDirty = false;
    private boolean aMediaDirty = false;

    // Defaults: ensure these files exist in resources
    private static final String DEFAULT_Q_IMAGE =
            FlashcardFormController.class.getResource("/com/example/flashcard/Style/logo/question.jpg").toExternalForm();
    private static final String DEFAULT_A_IMAGE =
            FlashcardFormController.class.getResource("/com/example/flashcard/Style/logo/Answer (2).png").toExternalForm();
    private static final String DEFAULT_Q_TEXT = "Question";
    private static final String DEFAULT_A_TEXT = "Answer";

    // If true, default image URLs are saved when fields are empty; otherwise defaults are preview-only
    private boolean persistDefaults = false;

    // Validation flag for dialog OK binding
    private final SimpleBooleanProperty valid = new SimpleBooleanProperty(false);

    public void setServices(FlashcardService flashcardService) {
        this.flashcardService = flashcardService;
    }

    public void setContext(String deckId, Flashcard existing) {
        this.deckId = deckId;
        this.existing = existing;

        if (existing != null) {
            if (existing.getTerm() != null) questionTextArea.setText(existing.getTerm());
            if (existing.getDefinition() != null) answerTextArea.setText(existing.getDefinition());
            if (existing.getQuestionMediaUrl() != null) questionImageField.setText(existing.getQuestionMediaUrl());
            if (existing.getAnswerMediaUrl() != null)   answerImageField.setText(existing.getAnswerMediaUrl());
        }

        // First render guarantees defaults show if fields are blank
        renderPreviewsAndTexts();
        validateNow();
    }

    @FXML
    private void initialize() {
        questionImageField.textProperty().addListener((o, a, b) -> {
            qMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });
        answerImageField.textProperty().addListener((o, a, b) -> {
            aMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });

        questionTextArea.textProperty().addListener((o, a, b) -> {
            renderPreviewsAndTexts();
            validateNow();
        });
        answerTextArea.textProperty().addListener((o, a, b) -> {
            renderPreviewsAndTexts();
            validateNow();
        });

        if (qChooseBtn != null) qChooseBtn.setOnAction(e -> {
            chooseLocalImage(questionImageField);
            qMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });
        if (aChooseBtn != null) aChooseBtn.setOnAction(e -> {
            chooseLocalImage(answerImageField);
            aMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });

        if (qClearBtn != null) qClearBtn.setOnAction(e -> {
            questionImageField.setText(persistDefaults ? DEFAULT_Q_IMAGE : "https://i.ibb.co/svHbbXsp/question.jpg");
            qMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });
        if (aClearBtn != null) aClearBtn.setOnAction(e -> {
            answerImageField.setText(persistDefaults ? DEFAULT_A_IMAGE : "https://i.ibb.co/QvC6C40F/image.png");
            aMediaDirty = true;
            renderPreviewsAndTexts();
            validateNow();
        });
    }

    // Always show some text and some image in the form
    private void renderPreviewsAndTexts() {
        // Text: if empty, show defaults in the TextAreas visually (but we’ll strip them on submit when not needed)
        if (isBlank(questionTextArea.getText())) {
            questionTextArea.setPromptText(DEFAULT_Q_TEXT); // better UX than forcing value
        } else {
            questionTextArea.setPromptText("");
        }
        if (isBlank(answerTextArea.getText())) {
            answerTextArea.setPromptText(DEFAULT_A_TEXT);
        } else {
            answerTextArea.setPromptText("");
        }

        // Images: if field blank, show default image in preview
        updateImagePreview(qPreview, orDefaultUrl(questionImageField.getText(), true));
        updateImagePreview(aPreview, orDefaultUrl(answerImageField.getText(), false));
    }

    private void updateImagePreview(ImageView view, String url) {
        try {
            view.setImage(new Image(url, true));
            view.setVisible(true);
        } catch (Exception ex) {
            view.setImage(null);
            view.setVisible(false);
        }
    }

    private String orDefaultUrl(String url, boolean isQuestion) {
        if (url != null && !url.trim().isEmpty()) return url.trim();
        return isQuestion ? DEFAULT_Q_IMAGE : DEFAULT_A_IMAGE;
    }

    public BooleanBinding validProperty() {
        return valid.and(new SimpleBooleanProperty(true));
    }

    public Flashcard submitAndReturn() {
        ensureValidOrThrow();
        try {
            // Text capture: use entered text; if empty, use defaults for transport but do not store literal defaults unless desired
            String qTextForm = trimOrNull(questionTextArea.getText());
            String aTextForm = trimOrNull(answerTextArea.getText());

            String qUrlForm = trimOrNull(questionImageField.getText());
            String aUrlForm = trimOrNull(answerImageField.getText());

            // Decide what to send:
            // - If persistDefaults is false: empty text -> null; empty image -> null (server clears), defaults are preview-only
            // - If persistDefaults is true: replace nulls with default values
            String qTextSend = qTextForm != null ? qTextForm : (persistDefaults ? DEFAULT_Q_TEXT : null);
            String aTextSend = aTextForm != null ? aTextForm : (persistDefaults ? DEFAULT_A_TEXT : null);
            String qUrlSend  = qUrlForm  != null ? qUrlForm  : (persistDefaults ? DEFAULT_Q_IMAGE : null);
            String aUrlSend  = aUrlForm  != null ? aUrlForm  : (persistDefaults ? DEFAULT_A_IMAGE : null);

            if (existing == null) {
                return flashcardService.createStr(deckId,
                        new FlashcardCreate(qTextSend, aTextSend, qUrlSend, aUrlSend));
            } else {
                // Use dirty flags for media so we only touch when the user edited; for this “always default” mode,
                // if not dirty and persistDefaults is true, we still keep existing media (omit); if false, omit as well.
                String qUrlPatch = qMediaDirty ? qUrlSend : null; // null here = omit unless user edited
                String aUrlPatch = aMediaDirty ? aUrlSend : null;

                // For text fields, include when present; to force defaults on edit when field empty and persistDefaults=true, include default text.
                String qTextPatch = (questionTextArea.getText() != null)
                        ? qTextSend // could be null or default depending on toggle
                        : null;
                String aTextPatch = (answerTextArea.getText() != null)
                        ? aTextSend
                        : null;

                return flashcardService.updateStr(existing.getId(),
                        new FlashcardUpdate(qTextPatch, aTextPatch, qUrlPatch, aUrlPatch));
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    public void ensureValidOrThrow() {
        // With “always defaults,” OK should be allowed even when fields are blank, since defaults cover empties
        boolean qOk = true;
        boolean aOk = true;
        if (!qOk || !aOk) throw new IllegalArgumentException("Provide text or image for both question and answer.");
    }

    private void validateNow() {
        // Always enable OK because defaults guarantee completeness
        valid.set(true);
        DialogPane pane = safePane();
        if (pane != null) {
            Button ok = (Button) pane.lookupButton(ButtonType.OK);
            if (ok != null) ok.setDisable(false);
        }
        if (errorLabel != null) errorLabel.setText("");
    }

    private void chooseLocalImage(TextField targetField) {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.webp"));
        File f = fc.showOpenDialog(targetField.getScene().getWindow());
        if (f != null) {
            targetField.setText(f.toURI().toString());
        }
    }

    private DialogPane safePane() {
        if (questionTextArea != null && questionTextArea.getScene() != null) {
            return (DialogPane) questionTextArea.getScene().getRoot();
        }
        return null;
    }

    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
