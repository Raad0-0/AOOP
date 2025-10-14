package com.example.flashcard;

import javafx.application.Platform;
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
    public static final String MANAGMENT = "management.fxml";
    public static final String MESSAGING = "messaging.fxml";
    public static final String POPUP = "popup.fxml";
    public static final String QUIZZES = "quiz-page.fxml";
    public static final String REGISTER = "register.fxml";
    public static final String WELCOME = "welcome.fxml";
    public static final String SEARCH = null;
    public static final String NOTE ="notes.fxml";
    public static final String DECK_FORM = "deck-form.fxml";
    public static final String DECK_LIST = "deck-list.fxml";
    public static final String FLASHCARDS = "flashcards.fxml";
    public static final String FLASHCARDS_FORM = "flashcard-form.fxml";
    public static final String QUIZ_TAKING = "quiz-taking.fxml";




    public static void switchScene(Node sourceNode, String fxmlFile, String title) {
        Runnable task = () -> {
            try {
                // Resolve resource relative to this class
                var url = SceneNavigator.class.getResource(fxmlFile);
                if (url == null) throw new IllegalStateException("FXML not found: " + fxmlFile);

                FXMLLoader loader = new FXMLLoader(url);
                Parent newRoot = loader.load();

                Scene scene = HelloApplication.getAppScene();
                if (scene == null) {
                    Stage stage = (Stage) sourceNode.getScene().getWindow();
                    scene = stage.getScene();
                }
                if (scene == null) {
                    // first time, build a new Scene
                    Stage stage = (Stage) sourceNode.getScene().getWindow();
                    scene = new Scene(newRoot);
                    stage.setScene(scene);
                } else {
                    scene.setRoot(newRoot);
                }

                if (title != null && !title.isEmpty()) {
                    HelloApplication.getPrimaryStage().setTitle(title);
                }
            } catch (Exception e) {
                System.err.println("Failed to switch to " + fxmlFile + ": " + e.getMessage());
                throw new RuntimeException("Navigation failed", e);
            }
        };

        if (Platform.isFxApplicationThread()) task.run();
        else Platform.runLater(task);
    }

    // Load FXML, let caller configure the controller, then set the scene.
    public static void switchScene(Node sourceNode,
                                   java.util.function.Consumer<javafx.fxml.FXMLLoader> config,
                                   String fxmlFile,
                                   String title) {
        Runnable task = () -> {
            try {
                var url = SceneNavigator.class.getResource(fxmlFile);
                if (url == null) throw new IllegalStateException("FXML not found: " + fxmlFile);
                FXMLLoader loader = new FXMLLoader(url);
                if (config != null) config.accept(loader);
                Parent newRoot = loader.load();

                javafx.scene.Scene scene = HelloApplication.getAppScene();
                if (scene == null) {
                    javafx.stage.Stage stage = (javafx.stage.Stage) sourceNode.getScene().getWindow();
                    scene = stage.getScene();
                }
                if (scene == null) {
                    javafx.stage.Stage stage = (javafx.stage.Stage) sourceNode.getScene().getWindow();
                    scene = new javafx.scene.Scene(newRoot);
                    stage.setScene(scene);
                } else {
                    // push current root for back()
                    javafx.scene.Parent current = (javafx.scene.Parent) scene.getRoot();
                    if (current != null) STACK.push(current);
                    scene.setRoot(newRoot);
                }
                if (title != null && !title.isEmpty()) {
                    HelloApplication.getPrimaryStage().setTitle(title);
                }
            } catch (Exception e) {
                System.err.println("Failed to switch (consumer) to " + fxmlFile + ": " + e.getMessage());
                throw new RuntimeException("Navigation failed", e);
            }
        };
        if (javafx.application.Platform.isFxApplicationThread()) task.run();
        else javafx.application.Platform.runLater(task);
    }




//    public static void switchScene(Node sourceNode, Parent newRoot, String title) {
//        Runnable task = () -> {
//            try {
//                Scene scene = HelloApplication.getAppScene();
//                if (scene == null) {
//                    Stage stage = (Stage) sourceNode.getScene().getWindow();
//                    scene = stage.getScene();
//                }
//                if (scene == null) {
//                    Stage stage = (Stage) sourceNode.getScene().getWindow();
//                    scene = new Scene(newRoot);
//                    stage.setScene(scene);
//                } else {
//                    scene.setRoot(newRoot);
//                }
//                if (title != null && !title.isEmpty()) {
//                    HelloApplication.getPrimaryStage().setTitle(title);
//                }
//            } catch (Exception e) {
//                System.err.println("Failed to switch scene: " + e.getMessage());
//                throw new RuntimeException("Navigation failed", e);
//            }
//        };
//        if (Platform.isFxApplicationThread()) task.run();
//        else Platform.runLater(task);
//    }


    // SceneNavigator.java
    private static final java.util.Deque<javafx.scene.Parent> STACK = new java.util.ArrayDeque<>();

    public static void back() {
        Runnable task = () -> {
            try {
                javafx.stage.Stage stage = HelloApplication.getPrimaryStage();
                javafx.scene.Scene scene = HelloApplication.getAppScene();
                if (scene == null && stage != null) scene = stage.getScene();
                if (scene == null) return;

                if (!STACK.isEmpty()) {
                    scene.setRoot(STACK.pop());
                } else if (stage != null) {
                    stage.close();
                }
            } catch (Exception e) {
                System.err.println("Back navigation failed: " + e.getMessage());
            }
        };
        if (javafx.application.Platform.isFxApplicationThread()) task.run();
        else javafx.application.Platform.runLater(task);
    }

    // Update your existing Parent overload to push current root
    public static void switchScene(Node sourceNode, Parent newRoot, String title) {
        Runnable task = () -> {
            try {
                javafx.scene.Scene scene = HelloApplication.getAppScene();
                if (scene == null) {
                    javafx.stage.Stage stage = (javafx.stage.Stage) sourceNode.getScene().getWindow();
                    scene = stage.getScene();
                }
                if (scene == null) {
                    javafx.stage.Stage stage = (javafx.stage.Stage) sourceNode.getScene().getWindow();
                    scene = new javafx.scene.Scene(newRoot);
                    stage.setScene(scene);
                } else {
                    javafx.scene.Parent current = (javafx.scene.Parent) scene.getRoot();
                    if (current != null) {
                        STACK.push(current);
                    }
                    scene.setRoot(newRoot);
                }
                if (title != null && !title.isEmpty()) {
                    HelloApplication.getPrimaryStage().setTitle(title);
                }
            } catch (Exception e) {
                throw new RuntimeException("Navigation failed", e);
            }
        };
        if (javafx.application.Platform.isFxApplicationThread()) task.run();
        else javafx.application.Platform.runLater(task);
    }


}
