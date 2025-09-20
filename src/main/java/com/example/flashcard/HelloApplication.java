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

        Parent root = FXMLLoader.load(getClass().getResource("welcome.fxml"));

        appScene = new Scene(root, APP_W, APP_H);

        stage.setTitle("CollabLearn");
        stage.setScene(appScene);

        stage.setMinWidth(APP_W); stage.setMinHeight(APP_H);
//        stage.setMaxWidth(APP_W); stage.setMaxHeight(APP_H);
//        stage.setResizable(false);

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