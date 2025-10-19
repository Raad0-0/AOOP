package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import javafx.application.Platform;

import java.net.http.HttpResponse;
import org.json.JSONObject;

/**
 * Controller class for login screen.
 */
public class LoginController {
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private ToggleButton kidsBtn;
    @FXML private ToggleButton generalBtn;
    @FXML private Label messageLabel;
    @FXML private Button googleBtn;

    @FXML
    public void initialize() {
        if (googleBtn != null) {
            googleBtn.setOnAction(this::handleGoogleDevLogin);
        }
    }

    @FXML
    private void handleLogin(ActionEvent event) {
        setMsg("");
        String email = safe(emailField.getText()).toLowerCase();
        String password = safe(passwordField.getText());
        if (email.isEmpty() || password.isEmpty()) {
            setMsg("Email and password are required");
            return;
        }
        String body = new JSONObject().put("email", email).put("password", password).toString();

        String url = "admin@example.com".equals(email) ? "/admin/auth/login" : "/auth/login";
        var req = ApiClient.postJson(url, body);
        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        JSONObject json = new JSONObject(resp.body());
                        onAuthSuccess(json, event);
                    } else {
                        setMsg("Login failed " + resp.statusCode() + ": " + resp.body());
                    }
                })
                .exceptionally(ex -> {
                    setMsg("Network error: " + rootCause(ex));
                    return null;
                });
    }

    @FXML
    private void handleGoogleDevLogin(ActionEvent event) {
        setMsg("");
        final String devEmail = "ava.guardian@example.com"; // or other test emails
//        final String devEmail = "omar.kid@example.com"; // or other test emails
//        final String devEmail = "elena.student@example.com"; // or other test emails
        final String devPassword = "Secret123!";
        String body = new JSONObject().put("email", devEmail).put("password", devPassword).toString();
        var req = ApiClient.postJson("/auth/login", body);
        ApiClient.http().sendAsync(req, java.net.http.HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        JSONObject json = new JSONObject(resp.body());
                        onAuthSuccess(json, event);
                    } else {
                        setMsg("Login failed " + resp.statusCode() + ": " + resp.body());
                    }
                })
                .exceptionally(ex -> {
                    setMsg("Network error: " + rootCause(ex));
                    return null;
                });
    }

    @FXML
    private void handleGoRegister(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.REGISTER, "Register");
    }

    @FXML
    private void handleForgot(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.FORGOT, "Forgot Password");
    }

    /**
     * Helper: makes input string safe.
     */
    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Show message on UI thread.
     */
    private void setMsg(String m) {
        Platform.runLater(() -> messageLabel.setText(m));
    }

    /**
     * Retrieve cause message from exception.
     */
    private static String rootCause(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }

    /**
     * Common post-auth success handler for login flows.
     */
    private void onAuthSuccess(JSONObject json, ActionEvent event) {
        String token = json.getString("token");
        JSONObject u = json.getJSONObject("user");
        String role = u.getString("role");
        String email = u.optString("email", "").toLowerCase();

        Session.getInstance().setToken(token);
        Session.getInstance().setUser(u);
        Session.getInstance().setUserId(u.optInt("user_id", u.optInt("id", 0)));

        if ("admin@example.com".equals(email)) {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/admin.fxml"));
                Parent root = loader.load();
                AdminPageController controller = loader.getController();
                controller.setUserService(new com.example.flashcard.service.http.HttpUserService(
                        com.example.flashcard.ApiClient.http(),
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        com.example.flashcard.ApiClient.baseUrl()
                ));
                controller.reloadUsers();
                SceneNavigator.switchScene((Node) event.getSource(), root, "Admin Dashboard");
            } catch (Exception ex) {
                setMsg("Failed to load admin dashboard: " + ex.getMessage());
            }
            return;
        }

        // Role selection and scene navigation for regular users stays as before...
        boolean wantsKids = kidsBtn != null && kidsBtn.isSelected();
        if (wantsKids && !"Kid".equals(role)) {
            setMsg("Selected Kids mode, but account role is " + role);
            return;
        }

        String target = switch (role) {
            case "Kid" -> SceneNavigator.KID_LIBRARY;
            case "Student" -> SceneNavigator.GENERAL_DASHBOARD;
            case "Guardian" -> SceneNavigator.GUARDIAN_DASHBOARD;
            default -> null;
        };
        if (target == null) {
            setMsg("Unknown role: " + role);
            return;
        }
        SceneNavigator.switchScene((Node) event.getSource(), target, "CollabLearn • " + role);
    }

}
