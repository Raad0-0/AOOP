package com.example.flashcard;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class SceneNavigator {

    // Centralized FXML file names
    public static final String ACHIEVEMENTS = "achievements.fxml";
    public static final String FLASHDECK = "flashdeck.fxml";
    public static final String FORGOT = "forgot-password.fxml";
    public static final String GENERAL_DASHBOARD = "general-dashboard.fxml";
    public static final String GENERAL_FLASHCARD = "general-flashcard.fxml";
    public static final String GUARDIAN_DASHBOARD = "guardian-dashboard.fxml";
    public static final String KID_FLASHCARD = "kid-flashcard.fxml";
    public static final String KID_LIBRARY = "kid-library.fxml";
    public static final String LOGIN = "login.fxml";
    public static final String MANAGMENT = "managment.fxml";
    public static final String MESSAGING = "messaging.fxml";
    public static final String POPUP = "popup.fxml";
    public static final String QUIZ = "quiz.fxml";
    public static final String QUIZZES = "quizzes.fxml";
    public static final String REGISTER = "register.fxml";
    public static final String WELCOME = "welcome.fxml";
    public static final String SEARCH = null;
    public static final String NOTE ="notes.fxml";
    public static final String CUSTOME_NOTE = "customize-note.fxml";
    public static final String CUSTOME_FLASHCARD = "customize-flashcard.fxml";


    public static void switchScene(Node sourceNode, String fxmlFile, String title) {
        try {
            Parent newRoot = FXMLLoader.load(SceneNavigator.class.getResource(fxmlFile));

            //reuse the one scene
            Scene scene = HelloApplication.getAppScene();

            if (scene == null) {
                Stage stage = (Stage) sourceNode.getScene().getWindow();
                scene = stage.getScene();
            }
            scene.setRoot(newRoot);

            if (title != null && !title.isEmpty()) {
                HelloApplication.getPrimaryStage().setTitle(title);
            }

        } catch (Exception e) {
            System.err.println("Failed to switch to " + fxmlFile + ": " + e.getMessage());
            throw new RuntimeException("Navigation failed", e);
        }
    }
}
