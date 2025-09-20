package com.example.flashcard;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.Duration;
import org.json.JSONObject;

public class RegisterController {

    // Wire these fx:id values in register.fxml
    @FXML private TextField nameField;             // Username field
    @FXML private TextField emailField;            // Email field
    @FXML private PasswordField passwordField;     // Password field
    @FXML private PasswordField confirmPasswordField; // Confirm password field
    @FXML private ComboBox<String> roleChoice;     // Role dropdown
    @FXML private Button registerButton;           // Register button
    @FXML private Hyperlink goToLoginLink;         // "Sign In" link
    @FXML private Label messageLabel;              // Status/error message label

    private final String signupApiUrl = "http://localhost:3000/auth/signup";

    @FXML
    private void initialize() {
        // Populate role options if not set in FXML
        if (roleChoice != null && roleChoice.getItems().isEmpty()) {
            roleChoice.getItems().addAll("Kid", "Student", "Guardian");
        }

        // Set default selection if none exists
        if (roleChoice != null && roleChoice.getSelectionModel().isEmpty() && !roleChoice.getItems().isEmpty()) {
            roleChoice.getSelectionModel().selectFirst();
        }

        // Wire button actions (can also be done in FXML with onAction)
        if (registerButton != null) {
            registerButton.setOnAction(e -> handleRegister());
        }

        if (goToLoginLink != null) {
            goToLoginLink.setOnAction(e -> SceneNavigator.switchScene(goToLoginLink, SceneNavigator.LOGIN, "Login"));
        }
    }

    @FXML
    private void handleRegister() {
        clearMessage();

        // Get form values
        String name = textOrEmpty(nameField);
        String email = textOrEmpty(emailField);
        String password = textOrEmpty(passwordField);
        String confirmPassword = textOrEmpty(confirmPasswordField);
        String role = roleChoice != null && roleChoice.getValue() != null ? roleChoice.getValue().trim() : "";

        // Frontend validation
        String error = validateInputs(name, email, password, confirmPassword, role);
        if (error != null) {
            setError(error);
            return;
        }

        // Disable UI during request
        setUiDisabled(true);
        setInfo("Creating account...");

        // Network call on background thread
        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("name", name);
                payload.put("email", email);
                payload.put("password", password);
                payload.put("confirmPassword", confirmPassword);
                payload.put("role", role);

                String response = ApiClient.postJson(signupApiUrl, payload.toString());
                JSONObject json = new JSONObject(response);

                // Update UI on JavaFX thread
                Platform.runLater(() -> {
                    if (json.has("user")) {
                        JSONObject user = json.optJSONObject("user");
                        String displayName = user != null ? user.optString("name", "User") : "User";
                        setSuccess("Account created! Welcome, " + displayName + ".");

                        // Navigate to login after brief delay
                        PauseTransition pause = new PauseTransition(Duration.seconds(1.5));
                        pause.setOnFinished(ev ->
                                SceneNavigator.switchScene(registerButton, SceneNavigator.LOGIN, "Login")
                        );
                        pause.play();

                    } else if (json.has("error")) {
                        setError(json.optString("error", "Registration failed."));
                        setUiDisabled(false);
                    } else {
                        setError("Unexpected response from server.");
                        setUiDisabled(false);
                    }
                });

            } catch (Exception ex) {
                Platform.runLater(() -> {
                    setError("Failed to connect to server. Please check your connection.");
                    setUiDisabled(false);
                });
                ex.printStackTrace();
            }
        }).start();
    }

    // ========== Helper Methods ==========

    private static String textOrEmpty(TextField tf) {
        return tf != null && tf.getText() != null ? tf.getText().trim() : "";
    }

    private String validateInputs(String name, String email, String password, String confirm, String role) {
        if (name.isEmpty() || email.isEmpty() || password.isEmpty() || confirm.isEmpty() || role.isEmpty()) {
            return "Please fill all fields.";
        }

        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return "Please enter a valid email address.";
        }

        if (password.length() < 6) {
            return "Password must be at least 6 characters.";
        }

        if (!password.equals(confirm)) {
            return "Passwords do not match.";
        }

        return null; // No errors
    }

    private void setUiDisabled(boolean disabled) {
        if (registerButton != null) registerButton.setDisable(disabled);
        if (nameField != null) nameField.setDisable(disabled);
        if (emailField != null) emailField.setDisable(disabled);
        if (passwordField != null) passwordField.setDisable(disabled);
        if (confirmPasswordField != null) confirmPasswordField.setDisable(disabled);
        if (roleChoice != null) roleChoice.setDisable(disabled);
        if (goToLoginLink != null) goToLoginLink.setDisable(disabled);
    }

    private void clearMessage() {
        if (messageLabel != null) {
            messageLabel.setText("");
            messageLabel.setStyle("");
        }
    }

    private void setError(String msg) {
        if (messageLabel != null) {
            messageLabel.setStyle("-fx-text-fill: #d32f2f;");
            messageLabel.setText(msg);
        }
    }

    private void setSuccess(String msg) {
        if (messageLabel != null) {
            messageLabel.setStyle("-fx-text-fill: #2e7d32;");
            messageLabel.setText(msg);
        }
    }

    private void setInfo(String msg) {
        if (messageLabel != null) {
            messageLabel.setStyle("-fx-text-fill: #1565c0;");
            messageLabel.setText(msg);
        }
    }
}
