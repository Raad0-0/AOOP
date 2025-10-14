package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import javafx.application.Platform;

import java.net.http.HttpResponse;

import org.json.JSONObject;

public class RegisterController {

    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> roleChoice;
    @FXML private Label messageLabel;
    @FXML private Hyperlink goToLoginLink;

    @FXML
    private void initialize() {
        goToLoginLink.setOnAction(this::handleGoLogin);
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        setMsg("");

        String name = safe(nameField.getText());
        String email = safe(emailField.getText()).toLowerCase();
        String pass = safe(passwordField.getText());
        String confirm = safe(confirmPasswordField.getText());
        String role = roleChoice.getValue();

        if (name.isEmpty() || email.isEmpty() || pass.isEmpty() || confirm.isEmpty() || role == null) {
            setMsg("All fields are required");
            return;
        }
        if (!email.contains("@") || !email.contains(".")) {
            setMsg("Invalid email");
            return;
        }
        if (pass.length() < 6) {
            setMsg("Password must be at least 6 characters");
            return;
        }
        if (!pass.equals(confirm)) {
            setMsg("Passwords do not match");
            return;
        }

        String body = new JSONObject()
                .put("name", name)
                .put("email", email)
                .put("password", pass)
                .put("confirmPassword", confirm)
                .put("role", role)
                .toString();

        var req = ApiClient.postJson("/auth/signup", body);

        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() == 201) {
                        setMsg("Registration successful. Please log in.");
                        Platform.runLater(() ->
                                SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.LOGIN, "Login"));
                    } else {
                        setMsg("Register failed " + resp.statusCode() + ": " + resp.body());
                    }
                })
                .exceptionally(ex -> { setMsg("Network error: " + rootCause(ex)); return null; });
    }

    private void handleGoLogin(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.LOGIN, "Login");
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private void setMsg(String m) { Platform.runLater(() -> messageLabel.setText(m)); }
    private static String rootCause(Throwable t) { while (t.getCause() != null) t = t.getCause(); return t.getClass().getSimpleName() + ": " + t.getMessage(); }
}
