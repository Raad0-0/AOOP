package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import javafx.application.Platform;

import java.net.http.HttpResponse;

import org.json.JSONObject;

public class LoginController {
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private ToggleButton kidsBtn;
    @FXML private ToggleButton generalBtn;
    @FXML private Label messageLabel;

    @FXML
    private Button googleBtn;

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
        if (email.isEmpty() || password.isEmpty()) { setMsg("Email and password are required"); return; }

        String body = new JSONObject().put("email", email).put("password", password).toString();

        var req = ApiClient.postJson("/auth/login", body);
        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        JSONObject json = new JSONObject(resp.body());
                        String token = json.getString("token");
                        JSONObject u = json.getJSONObject("user");
                        String role = u.getString("role");


                        Session.getInstance().setToken(token);
                        Session.getInstance().setUser(u);
                        Session.getInstance().setUserId(u.optInt("user_id", u.optInt("id", 0)));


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
                        if (target == null) { setMsg("Unknown role: " + role); return; }

                        Node source = (Node) event.getSource();
                        SceneNavigator.switchScene(source, target, "CollabLearn • " + role);
                    } else {
                        setMsg("Login failed " + resp.statusCode() + ": " + resp.body());
                    }
                })
                .exceptionally(ex -> { setMsg("Network error: " + rootCause(ex)); return null; });
    }
    // Inside LoginController



    private void handleGoogleDevLogin(javafx.event.ActionEvent event) {
        setMsg("");
        // DEV-ONLY fixed credentials; ensure this user exists in your DB
        final String devEmail = "ava.guardian@example.com";
//        final String devEmail = "elena.student@example.com";
//        final String devEmail = "omar.kid@example.com";
        final String devPassword = "Secret123!";

        String body = new org.json.JSONObject()
                .put("email", devEmail)
                .put("password", devPassword)
                .toString();

        var req = ApiClient.postJson("/auth/login", body);
        ApiClient.http().sendAsync(req, java.net.http.HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        org.json.JSONObject json = new org.json.JSONObject(resp.body());
                        onAuthSuccess(json, event);
                    } else {
                        setMsg("Login failed " + resp.statusCode() + ": " + resp.body());
                    }
                })
                .exceptionally(ex -> { setMsg("Network error: " + rootCause(ex)); return null; });
    }


    @FXML
    private void handleGoRegister(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.REGISTER, "Register");
    }

    @FXML
    private void handleForgot(ActionEvent event) {
        SceneNavigator.switchScene((Node) event.getSource(), SceneNavigator.FORGOT, "Forgot Password");
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private void setMsg(String m) { Platform.runLater(() -> messageLabel.setText(m)); }
    private static String rootCause(Throwable t) { while (t.getCause() != null) t = t.getCause(); return t.getClass().getSimpleName() + ": " + t.getMessage(); }

    // Centralized post-auth handling for both password and Google button flows
    private void onAuthSuccess(org.json.JSONObject json, javafx.event.ActionEvent event) {
        String token = json.getString("token"); // expects { token, user: {...} }
        org.json.JSONObject u = json.getJSONObject("user");
        String role = u.getString("role");

        // Save session
        Session.getInstance().setToken(token);
        Session.getInstance().setUser(u);
        Session.getInstance().setUserId(u.optInt("user_id", u.optInt("id", 0)));

        // Respect Kids toggle if present
        boolean wantsKids = kidsBtn != null && kidsBtn.isSelected();
        if (wantsKids && !"Kid".equals(role)) {
            setMsg("Selected Kids mode, but account role is " + role);
            return;
        }

        // Route by role
        String target = switch (role) {
            case "Kid" -> SceneNavigator.KID_LIBRARY;
            case "Student" -> SceneNavigator.GENERAL_DASHBOARD;
            case "Guardian" -> SceneNavigator.GUARDIAN_DASHBOARD;
            default -> null;
        };
        if (target == null) { setMsg("Unknown role: " + role); return; }

        javafx.scene.Node source = (javafx.scene.Node) event.getSource();
        SceneNavigator.switchScene(source, target, "CollabLearn • " + role);
    }


}
