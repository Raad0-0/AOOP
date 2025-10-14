package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import javafx.application.Platform;

import java.net.http.HttpResponse;

import org.json.JSONObject;

public class ForgotPasswordController {

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;

    // Forgot view
    @FXML private TextField emailField;
    @FXML private Label forgotMsg;
    @FXML private javafx.scene.layout.HBox forgotMsgBox;
    @FXML private javafx.scene.layout.VBox forgotView;

    // Reset view
    @FXML private TextField tokenField; // reserved for future token-based flow
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label resetMsg;
    @FXML private javafx.scene.layout.HBox resetMsgBox;
    @FXML private javafx.scene.layout.VBox resetView;

    @FXML
    private void initialize() {
        showForgot();
    }

    @FXML
    private void onSend(ActionEvent event) {
        String email = safe(emailField.getText()).toLowerCase();
        if (email.isEmpty()) { showForgotMsg("Email is required"); return; }

        String body = new JSONObject().put("email", email).toString();
        var req = ApiClient.postJson("/auth/check-email", body);

        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        boolean exists = new JSONObject(resp.body()).optBoolean("exists", false);
                        if (exists) {
                            showForgotMsg("Account found. Enter a new password below.");
                            showReset();
                        } else {
                            showForgotMsg("No account found for that email.");
                        }
                    } else {
                        showForgotMsg("Request failed: " + resp.statusCode() + " - " + resp.body());
                    }
                })
                .exceptionally(ex -> { showForgotMsg("Network error: " + rootCause(ex)); return null; });
    }

    @FXML
    private void onReset(ActionEvent event) {
        String email = safe(emailField.getText()).toLowerCase();
        String pass = safe(newPasswordField.getText());
        String confirm = safe(confirmPasswordField.getText());

        if (email.isEmpty() || pass.isEmpty() || confirm.isEmpty()) { showResetMsg("All fields are required"); return; }
        if (pass.length() < 6) { showResetMsg("Password must be at least 6 characters"); return; }
        if (!pass.equals(confirm)) { showResetMsg("Passwords do not match"); return; }

        String body = new JSONObject()
                .put("email", email)
                .put("newPassword", pass)
                .toString();

        var req = ApiClient.postJson("/auth/reset-password", body);

        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        showResetMsg("Password reset successful. Please log in.");
                        Platform.runLater(() ->
                                SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.LOGIN, "Login"));
                    } else {
                        showResetMsg("Reset failed: " + resp.statusCode() + " - " + resp.body());
                    }
                })
                .exceptionally(ex -> { showResetMsg("Network error: " + rootCause(ex)); return null; });
    }

    @FXML
    private void onBackToLogin(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.LOGIN, "Login");
    }

    @FXML
    private void showResetFromForgot(ActionEvent event) { showReset(); }
    @FXML
    private void showForgotFromReset(ActionEvent event) { showForgot(); }

    private void showForgot() {
        Platform.runLater(() -> {
            forgotView.setManaged(true);  forgotView.setVisible(true);
            resetView.setManaged(false);  resetView.setVisible(false);
            forgotMsgBox.setManaged(false); forgotMsgBox.setVisible(false);
        });
    }

    private void showReset() {
        Platform.runLater(() -> {
            resetView.setManaged(true);  resetView.setVisible(true);
            forgotView.setManaged(false);  forgotView.setVisible(false);
            resetMsgBox.setManaged(false); resetMsgBox.setVisible(false);
        });
    }

    private void showForgotMsg(String msg) {
        Platform.runLater(() -> {
            forgotMsg.setText(msg);
            forgotMsgBox.setManaged(true); forgotMsgBox.setVisible(true);
        });
    }

    private void showResetMsg(String msg) {
        Platform.runLater(() -> {
            resetMsg.setText(msg);
            resetMsgBox.setManaged(true); resetMsgBox.setVisible(true);
        });
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static String rootCause(Throwable t) { while (t.getCause() != null) t = t.getCause(); return t.getClass().getSimpleName() + ": " + t.getMessage(); }
}
