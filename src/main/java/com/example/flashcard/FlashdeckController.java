package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

public class FlashdeckController {
    @FXML
    HBox dashboardButton;
    @FXML
    HBox flashcardButton;
    @FXML
    HBox quizzesButton;
    @FXML
    HBox noteButton;
    @FXML
    HBox messagingButton;
    @FXML
    Button searchButton;
    @FXML
    Button flashcardNav;
    @FXML
    Button messagingNav;
    @FXML
    Button quizzesNav;
    @FXML
    TextField searchText;
    @FXML
    Button profileImageButton;
    @FXML
    Button noteNav;
    @FXML
    Button dashboardNav;
    @FXML
    Button CreateFlashcardButton;
    @FXML
    Button viewDeck;


    @FXML
    private void initialize() {

        if (dashboardButton != null) {
            dashboardButton.setOnMouseClicked(
                    e -> SceneNavigator.switchScene(dashboardButton, SceneNavigator.GENERAL_DASHBOARD, "dashboard"));
        }

        if (flashcardButton != null) {
            flashcardButton.setOnMouseClicked(e -> SceneNavigator.switchScene(flashcardButton, SceneNavigator.FLASHDECK, ""));
        }

        if (messagingButton != null) {
            messagingButton.setOnMouseClicked(e -> SceneNavigator.switchScene(messagingButton, SceneNavigator.MESSAGING, ""));
        }

        if (searchButton != null) {
            searchButton.setOnAction(
                    e -> SceneNavigator.switchScene(searchButton, SceneNavigator.SEARCH, searchText.getText()));
        }
        if (flashcardNav != null) {
            flashcardNav.setOnAction(e -> SceneNavigator.switchScene(flashcardNav, SceneNavigator.FLASHDECK, ""));
        }
        if (messagingNav != null) {
            messagingNav.setOnAction(e -> SceneNavigator.switchScene(messagingNav, SceneNavigator.MESSAGING, ""));
        }
        if (quizzesNav != null) {
            quizzesNav.setOnAction(e -> SceneNavigator.switchScene(quizzesNav, SceneNavigator.QUIZZES, ""));
        }
        if (quizzesButton != null) {
            quizzesNav.setOnAction(e -> SceneNavigator.switchScene(quizzesButton, SceneNavigator.QUIZZES, ""));
        }
        if (profileImageButton != null) {
            profileImageButton.setOnAction(
                    e -> SceneNavigator.switchScene(profileImageButton, SceneNavigator.GENERAL_DASHBOARD, ""));
        }
        if (noteButton != null) {
            noteButton.setOnMouseClicked(e -> SceneNavigator.switchScene(noteButton, SceneNavigator.NOTE, "Note"));
        }
        if (noteNav != null) {
            noteNav.setOnAction(e -> SceneNavigator.switchScene(noteNav, SceneNavigator.NOTE, "Note"));
        }
        if (dashboardNav != null) {
            dashboardNav.setOnAction(
                    e -> SceneNavigator.switchScene(dashboardNav, SceneNavigator.GENERAL_DASHBOARD, "dashboard"));
        }
        if (CreateFlashcardButton != null) {
            CreateFlashcardButton.setOnAction(
                    e -> SceneNavigator.switchScene(CreateFlashcardButton, SceneNavigator.CUSTOME_FLASHCARD, "Create Flashcard"));
        }
        if (viewDeck != null) {
            viewDeck.setOnAction(e -> SceneNavigator.switchScene(viewDeck, SceneNavigator.GENERAL_FLASHCARD, "View Deck"));
        }
    }
}
