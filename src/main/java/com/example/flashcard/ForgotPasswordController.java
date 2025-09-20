package com.example.flashcard;

import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.json.JSONObject;

public class ForgotPasswordController {

    // Step containers
    @FXML private VBox stepVerify;
    @FXML private VBox stepReset;

    // Step 1 controls
    @FXML private TextField emailField;
    @FXML private Button checkEmailButton;
    @FXML private Label messageLabel1;
    @FXML private Hyperlink backToLoginLink1;

    // Step 2 controls
    @FXML private Label emailInfoLabel;
    @FXML private PasswordField newPasswordField;
    @FXML private TextField newPasswordText;          // visible text mirror
    @FXML private Button toggleNewPass;

    @FXML private PasswordField confirmPasswordField;
    @FXML private TextField confirmPasswordText;      // visible text mirror
    @FXML private Button toggleConfirmPass;

    @FXML private Button resetButton;
    @FXML private Label messageLabel2;
    @FXML private Hyperlink backToLoginLink2;

    // Endpoints
    private final String checkEmailUrl = "http://localhost:3000/auth/check-email";
    private final String resetDirectUrl = "http://localhost:3000/auth/reset-password";

    private String verifiedEmail = null;

    @FXML
    private void initialize() {
        // Wire actions
        if (checkEmailButton != null) checkEmailButton.setOnAction(e -> handleCheckEmail());
        if (resetButton != null) resetButton.setOnAction(e -> handleResetPassword());
        if (backToLoginLink1 != null) backToLoginLink1.setOnAction(e -> SceneNavigator.switchScene(backToLoginLink1, SceneNavigator.LOGIN, "Login"));
        if (backToLoginLink2 != null) backToLoginLink2.setOnAction(e -> SceneNavigator.switchScene(backToLoginLink2, SceneNavigator.LOGIN, "Login"));

        // Eye toggles
        if (toggleNewPass != null) toggleNewPass.setOnAction(e -> togglePasswordVisibility(newPasswordField, newPasswordText, toggleNewPass));
        if (toggleConfirmPass != null) toggleConfirmPass.setOnAction(e -> togglePasswordVisibility(confirmPasswordField, confirmPasswordText, toggleConfirmPass));
    }

    // Step 1: verify the email exists
    private void handleCheckEmail() {
        String email = text(emailField);
        messageLabel1.setText("");

        if (email.isEmpty()) {
            messageLabel1.setText("Please enter your email address.");
            return;
        }
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            messageLabel1.setText("Please enter a valid email address.");
            return;
        }

        checkEmailButton.setDisable(true);
        messageLabel1.setStyle("-fx-text-fill: #1565c0;");
        messageLabel1.setText("Checking email...");

        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("email", email);

                String res = ApiClient.postJson(checkEmailUrl, payload.toString());
                // Be tolerant if server sends non-JSON
                if (res == null || res.isBlank() || !res.trim().startsWith("{")) {
                    postStep1Error("Server error while checking email.");
                    return;
                }
                JSONObject json = new JSONObject(res);

                if (json.has("exists") && json.getBoolean("exists")) {
                    // Success: show reset step
                    javafx.application.Platform.runLater(() -> {
                        verifiedEmail = email.toLowerCase();
                        emailInfoLabel.setText("for: " + verifiedEmail);
                        stepVerify.setVisible(false);
                        stepVerify.setManaged(false);
                        stepReset.setVisible(true);
                        stepReset.setManaged(true);
                        messageLabel2.setText("");
                    });
                } else if (json.has("error")) {
                    postStep1Error(json.optString("error", "Email not found."));
                } else {
                    postStep1Error("Email not found.");
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                postStep1Error("Failed to contact server.");
            }
        }).start();
    }

    private void postStep1Error(String msg) {
        javafx.application.Platform.runLater(() -> {
            messageLabel1.setStyle("-fx-text-fill: #d32f2f;");
            messageLabel1.setText(msg);
            checkEmailButton.setDisable(false);
        });
    }

    // Step 2: reset password directly
    private void handleResetPassword() {
        messageLabel2.setText("");

        String newPass = getCurrentText(newPasswordField, newPasswordText);
        String confirm = getCurrentText(confirmPasswordField, confirmPasswordText);

        if (verifiedEmail == null) {
            messageLabel2.setText("No verified email. Go back and verify first.");
            return;
        }
        if (newPass.isEmpty() || confirm.isEmpty()) {
            messageLabel2.setText("Please fill all fields.");
            return;
        }
        if (newPass.length() < 6) {
            messageLabel2.setText("Password must be at least 6 characters.");
            return;
        }
        if (!newPass.equals(confirm)) {
            messageLabel2.setText("Passwords do not match.");
            return;
        }

        resetButton.setDisable(true);
        messageLabel2.setStyle("-fx-text-fill: #1565c0;");
        messageLabel2.setText("Updating password...");

        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("email", verifiedEmail);
                payload.put("newPassword", newPass);

                String res = ApiClient.postJson(resetDirectUrl, payload.toString());
                if (res == null || res.isBlank() || !res.trim().startsWith("{")) {
                    postStep2Error("Server error while resetting password.");
                    return;
                }
                JSONObject json = new JSONObject(res);

                if (json.has("error")) {
                    postStep2Error(json.getString("error"));
                } else {
                    javafx.application.Platform.runLater(() -> {
                        messageLabel2.setStyle("-fx-text-fill: #2e7d32;");
                        messageLabel2.setText("Password reset successful! Redirecting to login...");
                        PauseTransition pause = new PauseTransition(Duration.seconds(1.2));
                        pause.setOnFinished(ev ->
                                SceneNavigator.switchScene(resetButton, SceneNavigator.LOGIN, "Login")
                        );
                        pause.play();
                    });
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                postStep2Error("Failed to contact server.");
            }
        }).start();
    }

    private void postStep2Error(String msg) {
        javafx.application.Platform.runLater(() -> {
            messageLabel2.setStyle("-fx-text-fill: #d32f2f;");
            messageLabel2.setText(msg);
            resetButton.setDisable(false);
        });
    }

    // Password visibility toggle: swap PasswordField and TextField with same content
    private void togglePasswordVisibility(PasswordField pf, TextField tf, Button iconBtn) {
        if (pf.isVisible()) {
            tf.setText(pf.getText());
            pf.setVisible(false);
            pf.setManaged(false);
            tf.setVisible(true);
            tf.setManaged(true);
            iconBtn.getStyleClass().add("open"); // switch icon via CSS class
        } else {
            pf.setText(tf.getText());
            tf.setVisible(false);
            tf.setManaged(false);
            pf.setVisible(true);
            pf.setManaged(true);
            iconBtn.getStyleClass().remove("open");
        }
    }

    private static String text(TextField tf) {
        return tf != null && tf.getText() != null ? tf.getText().trim() : "";
    }

    private static String getCurrentText(PasswordField pf, TextField tf) {
        return pf.isVisible() ? text(pf) : text(tf);
    }
}
