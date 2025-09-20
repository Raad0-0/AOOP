package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class KidLibraryControllerr {
    @FXML
    Button kidDashboardButton;
    @FXML
    Button kidFlashcardButton;
    @FXML
    HBox kidProfileImageButton;
    //statusbutton baad ase
    //add user baad ase
    @FXML
    VBox goToKidFlashCard;


    @FXML
    private void initialize() {

        if (kidDashboardButton != null) {
            kidDashboardButton.setOnAction(
                    e -> SceneNavigator.switchScene(kidDashboardButton, SceneNavigator.ACHIEVEMENTS, "dashboard"));
        }

        if (kidFlashcardButton != null) {
            kidFlashcardButton.setOnAction(e -> SceneNavigator.switchScene(kidFlashcardButton, SceneNavigator.KID_LIBRARY, ""));
        }


        if (kidProfileImageButton != null) {
            kidProfileImageButton.setOnMouseClicked(e -> SceneNavigator.switchScene(kidProfileImageButton, SceneNavigator.ACHIEVEMENTS, ""));
        }

        if (goToKidFlashCard != null) {
            goToKidFlashCard.setOnMouseClicked(e -> SceneNavigator.switchScene(goToKidFlashCard, SceneNavigator.KID_FLASHCARD, "Kid Flashcard"));
            
        }
    }
}
