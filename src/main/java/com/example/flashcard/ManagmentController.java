package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

public class ManagmentController {
    @FXML
    HBox dashboardButton;
    @FXML
    Button messagingButton;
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
    Hyperlink quizPagesLink;
    @FXML
    Button reviewButton;
    @FXML
    Button userManagementButton;
    @FXML
    Button profileImageButton;
    //statusbutton baad ase
    //add user baad ase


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
            messagingButton.setOnAction(e -> SceneNavigator.switchScene(messagingButton, SceneNavigator.MESSAGING, ""));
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

        if(userManagementButton != null) {
            userManagementButton.setOnAction(e -> SceneNavigator.switchScene(userManagementButton, SceneNavigator.MANAGMENT, "User Management"));
        }

        if (profileImageButton != null) {
            profileImageButton.setOnAction(e -> SceneNavigator.switchScene(profileImageButton, SceneNavigator.GENERAL_DASHBOARD, ""));
        }

    }
}
