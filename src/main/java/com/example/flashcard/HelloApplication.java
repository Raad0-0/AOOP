package com.example.flashcard;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    public static final double APP_W = 1200, APP_H = 800;

    private static Stage primaryStage;
    private static Scene appScene;


    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        var url = getClass().getResource("login.fxml");
        if (url == null) throw new IllegalStateException("welcome.fxml not found");
        Parent root = FXMLLoader.load(url);

        appScene = new Scene(root, APP_W, APP_H);

        var css = getClass().getResource("/com/example/flashcard/Style/app.css");
        if (css != null) appScene.getStylesheets().add(css.toExternalForm());

        stage.setTitle("CollabLearn");
        stage.setScene(appScene);
        stage.setMinWidth(APP_W); stage.setMinHeight(APP_H);
        stage.show();
    }



    public static Stage getPrimaryStage(){
        return primaryStage;
    }

    public static Scene getAppScene(){
        return appScene;
    }


    public static void main(String[] args) {
        launch();
    }


}