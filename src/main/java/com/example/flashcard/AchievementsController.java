package com.example.flashcard;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONArray;
import org.json.JSONObject;

public class AchievementsController {

    @FXML private Label totalXpLabel;
    @FXML private ProgressBar totalXpProgress;

    @FXML private Label streakLabel;
    @FXML private ProgressBar streakProgress;

    @FXML private Label userNameLabel;

    @FXML private HBox kidFlashcardButton;


    @FXML private Label xpValueLabel;
    @FXML private ProgressBar xpProgressBar;
    @FXML private Label miniNameLabel;
    @FXML private Label miniLevelLabel;
    @FXML private ProgressBar miniProgressBar;
    @FXML private Label miniHintLabel;

    @FXML private Label myBadgesCountLabel;
    @FXML private HBox myBadgesHBox;

    private HttpClient http;

    @FXML
    public void initialize() {
        http = HttpClient.newHttpClient();
        loadSummary();
        loadAchievements();

        if(kidFlashcardButton != null){
            kidFlashcardButton.setOnMouseClicked(event -> {
                SceneNavigator.switchScene(kidFlashcardButton, SceneNavigator.KID_LIBRARY, "Kid Library");
            });
        }

        // 1) Resolve display name from Session.user JSON or token
        var s = Session.getInstance();
        String display = null;

        // Prefer explicit user JSON if present
        var u = s.getUser();
        if (u != null) {
            // Your schema has "name" and "email"
            display = u.optString("name", "").trim();
            if (display.isEmpty()) display = u.optString("email", "").trim();
        }

        // If user JSON is not set, try cached fields (if you store them elsewhere)
        if (display == null || display.isBlank()) {
            // Optionally decode from token payload if you embed name/email claims
            // s.applyRoleFromTokenIfMissing() only sets role; extend similarly for name/email if you add those claims.
            display = "User";
        }

        if (userNameLabel != null) userNameLabel.setText(display);


    }

    private void loadSummary() {
        HttpRequest req = ApiClient.getAuthJson("/achievements/summary");
        http.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() == 200) {
                        JSONObject body = new JSONObject(resp.body());
                        int totalXp = body.optInt("total_xp", 0);
                        int xpToday = body.optInt("xp_today", 0);
                        int streak = body.optInt("streak", 0);

                        Platform.runLater(() -> {
                            if (totalXpLabel != null) totalXpLabel.setText(totalXp + " XP");
                            if (totalXpProgress != null) totalXpProgress.setProgress(Math.min(xpToday / 100.0, 1.0));

                            if (streakLabel != null) streakLabel.setText(String.valueOf(streak));
                            if (streakProgress != null) streakProgress.setProgress(Math.min(streak / 30.0, 1.0));

                            if (userNameLabel != null) userNameLabel.setText("Leo");  // or dynamic user name

                            // Update other mini HUD fields
                            if (xpValueLabel != null) xpValueLabel.setText(totalXp + " XP");
                            if (xpProgressBar != null) xpProgressBar.setProgress(Math.min(xpToday / 100.0, 1.0));
                            if (miniNameLabel != null) miniNameLabel.setText("Leo");
                            if (miniLevelLabel != null) miniLevelLabel.setText("Level " + (totalXp / 300));
                            if (miniProgressBar != null) miniProgressBar.setProgress(Math.min(xpToday / 100.0, 1.0));
                            if (miniHintLabel != null) miniHintLabel.setText("Weekly Goal Progress");
                        });
                    }
                });
    }

    private void loadAchievements() {
        HttpRequest req = ApiClient.getAuthJson("/achievements");
        http.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() == 200) {
                        JSONArray badges = new JSONArray(resp.body());
                        Platform.runLater(() -> {
                            myBadgesHBox.getChildren().clear();
                            myBadgesCountLabel.setText("My Badges (" + badges.length() + ")");
                            for (int i = 0; i < badges.length(); i++) {
                                JSONObject badge = badges.getJSONObject(i);
                                VBox badgeBox = new VBox(6);
                                badgeBox.getStyleClass().add("badge-box");

                                ImageView icon = new ImageView(new Image(getClass().getResourceAsStream("/com/example/flashcard/Style/logo/generated-image (1).png")));
                                icon.setFitWidth(44);
                                icon.setFitHeight(44);
                                icon.setPreserveRatio(true);

                                Label label = new Label(badge.optString("type"));
                                label.getStyleClass().add("badge-label");
                                label.setWrapText(true);

                                badgeBox.getChildren().addAll(icon, label);
                                myBadgesHBox.getChildren().add(badgeBox);
                            }
                        });
                    }
                });
    }
}
