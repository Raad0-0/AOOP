package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

public class GuardianDashboardController {
    @FXML
    HBox dashboardButton;
    @FXML
    HBox messagingButton;
    @FXML
    HBox flashcardButton;
    @FXML
    Button searchButton;
    @FXML
    Button flashcardNav;
    @FXML
    Button messagingNav;
    @FXML
    Button quizzesNav;
    @FXML
    HBox quizzesButton;
    @FXML
    TextField searchText;
    @FXML
    HBox noteButton;
    @FXML
    Button noteNav;
    @FXML
    Button profileImageButton;
    //statusbutton baad ase
    //add user baad ase


    @FXML
    private void initialize() {

        if (dashboardButton != null) {
            dashboardButton.setOnMouseClicked(
                    e -> SceneNavigator.switchScene(dashboardButton, SceneNavigator.GUARDIAN_DASHBOARD, "dashboard"));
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
            profileImageButton.setOnAction(e -> SceneNavigator.switchScene(profileImageButton, SceneNavigator.GUARDIAN_DASHBOARD, ""));
        }

        if (noteButton != null) {
            noteButton.setOnMouseClicked(e -> SceneNavigator.switchScene(noteButton, SceneNavigator.NOTE, ""));
            
        }

    }
}
