package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class AchievementController {
    @FXML
    VBox kidDashboardButton;
    @FXML
    HBox kidFlashcardButton;
    @FXML
    Button kidProfileImageButton;
    @FXML
    Button goToKidFlashCard;


    @FXML
    private void initialize() {

        if (kidDashboardButton != null) {
            kidDashboardButton.setOnMouseClicked(
                    e -> SceneNavigator.switchScene(kidDashboardButton, SceneNavigator.ACHIEVEMENTS, "dashboard"));
        }

        if (kidFlashcardButton != null) {
            kidFlashcardButton.setOnMouseClicked(e -> SceneNavigator.switchScene(kidFlashcardButton, SceneNavigator.KID_LIBRARY, ""));
        }


        if (kidProfileImageButton != null) {
            kidProfileImageButton.setOnAction(e -> SceneNavigator.switchScene(kidProfileImageButton, SceneNavigator.ACHIEVEMENTS, ""));
        }

        if (goToKidFlashCard != null) {
            goToKidFlashCard.setOnAction(e -> SceneNavigator.switchScene(goToKidFlashCard, SceneNavigator.KID_FLASHCARD, "Kid Flashcard"));
            
        }
    }
}
