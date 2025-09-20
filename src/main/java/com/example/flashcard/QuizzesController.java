package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

public class QuizzesController {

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
    Button quizzesButton;
    @FXML
    TextField searchText;
    @FXML
    Label quizPagesLink;
    @FXML
    Button reviewButton;
    @FXML
    Button ProfileImagesButton;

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
        if (ProfileImagesButton != null) {
            ProfileImagesButton.setOnAction(e -> SceneNavigator.switchScene(ProfileImagesButton, SceneNavigator.GENERAL_DASHBOARD, "Profile Images"));
        }

    }

}
