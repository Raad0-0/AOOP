package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;

public class WelcomeController {

    @FXML
    Button loginButton;


    @FXML
    public void initialize() {
        if (loginButton != null) {
            loginButton.setOnAction(e -> SceneNavigator.switchScene(loginButton,SceneNavigator.LOGIN, "LOGIN"));
        }
    }

    


}
