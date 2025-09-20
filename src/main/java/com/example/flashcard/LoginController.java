package com.example.flashcard;

import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.Duration;
import org.json.JSONObject;

public class LoginController {
    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label messageLabel;
    @FXML
    private Button loginButton;
    @FXML
    private Hyperlink goTOForgotPassword;
    @FXML
    private Hyperlink goTORegister;

    private final String loginApiUrl = "http://localhost:3000/auth/login";

    @FXML
    private void initialize() {
        //Wire Button actions
        if (goTOForgotPassword != null) {
            goTOForgotPassword.setOnAction(e -> SceneNavigator.switchScene(goTOForgotPassword, SceneNavigator.FORGOT, "Forgot Password"));
        }

        if (goTORegister != null) {
            goTORegister.setOnAction(e -> SceneNavigator.switchScene(goTORegister, SceneNavigator.REGISTER, "Register"));
        }

        if (loginButton != null) {
            loginButton.setOnAction(e -> handleLogin());
        }
    }

    @FXML
    private void handleLogin() {
        String email = emailField.getText();
        String password = passwordField.getText();

        // Simple validation
        if (email.isEmpty() || password.isEmpty()) {
            messageLabel.setText("Please enter email and password.");
            return;
        }

        try {
            JSONObject payload = new JSONObject();
            payload.put("email", email);
            payload.put("password", password);


            System.out.println("Login payload: " + payload.toString());

            String response = ApiClient.postJson(loginApiUrl, payload.toString());
            JSONObject jsonResponse = new JSONObject(response);

            if (jsonResponse.has("error")) {
                messageLabel.setText("Error: " + jsonResponse.getString("error"));
            } else {
                // Login successful - backend returns user_id, name, email, role
                messageLabel.setText("Login Successful! Welcome " + jsonResponse.getString("name"));

                PauseTransition pause = new PauseTransition(Duration.seconds(.2));
                pause.setOnFinished(ev ->
                        SceneNavigator.switchScene(loginButton, SceneNavigator.FLASHDECK, "FLASHDECKS")
                );
                pause.play(); // Don't forget to start the pause!
            }

        } catch (Exception e) {
            e.printStackTrace();
            messageLabel.setText("Failed to connect to the server.");
        }
    }
}
