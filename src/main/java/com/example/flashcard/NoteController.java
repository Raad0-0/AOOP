package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

public class NoteController {
    @FXML
    HBox noteButton;
    @FXML
    HBox flashcardButton;
    @FXML
    Button profileImageButton;
    @FXML
    Button addNoteButton;
    @FXML
    HBox dashboardButton;

    @FXML
    private void initialize() {
        if (noteButton != null) {
            noteButton.setOnMouseClicked(e -> SceneNavigator.switchScene(noteButton, SceneNavigator.NOTE, "Note"));
        }
        if (flashcardButton != null) {
            flashcardButton.setOnMouseClicked(e -> SceneNavigator.switchScene(flashcardButton, SceneNavigator.GENERAL_FLASHCARD, "Flashcard"));
        }
        if (profileImageButton != null) {
            profileImageButton.setOnAction(e -> SceneNavigator.switchScene(profileImageButton, SceneNavigator.GENERAL_DASHBOARD, "Note"));
        }
        if (addNoteButton != null) {
            addNoteButton.setOnAction(e -> SceneNavigator.switchScene(addNoteButton, SceneNavigator.CUSTOME_NOTE, "Add Note"));
        }
        if (dashboardButton != null) {
            dashboardButton.setOnMouseClicked(e -> SceneNavigator.switchScene(dashboardButton, SceneNavigator.GENERAL_DASHBOARD, "Dashboard"));
        }
    }   
    

}
