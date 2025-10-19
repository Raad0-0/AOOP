package com.example.flashcard;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.http.HttpResponse;

public class GeneralDashboardController {

    @FXML
    private Label welcomeName;
    // Header KPIs
    @FXML private Label kpiActiveSpaces;
    @FXML private Label kpiPendingQuizzes;
    @FXML private Label kpiUnreadMessages;

    // Sidebar/top nav hooks
    @FXML private HBox flashcardsButton; // optional if present in your general FXML
    @FXML private HBox quizzesButton;
    @FXML private HBox messagingButton;
    @FXML private Button logoutButton;
    @FXML private  HBox noteButton;

    // Sections
    @FXML private HBox spacesRow;           // cards for decks/quizzes as "spaces"
    @FXML private VBox activityListBox;     // optional recent activity list

    //quick access
    @FXML private Button manageDeckButton;
    @FXML private Button goToQuizzes;
    @FXML private Button goToFlashdeck;
    @FXML private Button goToNotes;

    @FXML
    private void initialize() {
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

        if (welcomeName != null) welcomeName.setText(display);

        wireNav();
        loadKpis();
        loadSpaces();
        loadActivity(); // optional; comment out if not present in FXML
    }

    private void wireNav() {
        if (flashcardsButton != null) flashcardsButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.FLASHDECK, "Flashcards"));
        if (quizzesButton != null) quizzesButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.QUIZZES, "Quizzes"));
        if (messagingButton != null) messagingButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.MESSAGING, "Messaging"));
        if ( noteButton != null) noteButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.NOTE, "Notes"));
        if (logoutButton != null) logoutButton.setOnAction(e -> {
            Session.getInstance().setToken(null);
            SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.LOGIN, "Login");
        });

        if (manageDeckButton != null) manageDeckButton.setOnAction(this::openDecks);
        if (goToQuizzes != null){
            goToQuizzes.setOnAction(event -> SceneNavigator.switchScene(goToQuizzes, SceneNavigator.QUIZZES, "Quizzes"));
        }
        if (goToNotes != null){
            goToNotes.setOnAction(event -> SceneNavigator.switchScene(goToQuizzes, SceneNavigator.NOTE, "Notes"));
        }
        if (goToFlashdeck != null){
            goToFlashdeck.setOnAction(event -> SceneNavigator.switchScene(goToQuizzes, SceneNavigator.FLASHDECK, "Flashcard Deck"));
        }
    }

    private void openDecks(javafx.event.ActionEvent e) {
        try {
//            System.out.println("Try1: " + SceneNavigator.class.getResource("/com/example/flashcard/decks.fxml"));
//            System.out.println("Try2: " + getClass().getResource("/com/example/flashcard/decks.fxml"));
//            System.out.println("Try3: " + ClassLoader.getSystemResource("com/example/flashcard/decks.fxml"));
            System.out.println("JWT in Session = " + ApiClient.token());
            var http = ApiClient.http(); // reuse your shared client
            var om = new com.fasterxml.jackson.databind.ObjectMapper();
            String baseUrl = ApiClient.baseUrl(); // derive from your ApiClient
            java.util.function.Supplier<String> token = () -> Session.getInstance().getToken(); // or ApiClient.token()


            var deckService = new com.example.flashcard.service.http.HttpDeckService(http, om, baseUrl, token);
            var flashService = new com.example.flashcard.service.http.HttpFlashcardService(http, om, baseUrl, token);

            var url = SceneNavigator.class.getResource("/com/example/flashcard/decks.fxml");
            if (url == null) throw new IllegalStateException("Missing FXML: /com.example.flashcard/decks.fxml");
            var loader = new javafx.fxml.FXMLLoader(url);
            javafx.scene.Parent root = loader.load();
            var controller = (com.example.flashcard.DecksController) loader.getController();
            // If userId is needed ,and you have it in Session, pass it; otherwise null is fine because listMine uses JWT
            java.util.UUID userId = null;
            controller.setServices(deckService, flashService, userId);

            com.example.flashcard.SceneNavigator.switchScene((javafx.scene.Node) e.getSource(), root, "Manage Decks");
            System.out.println("JWT=" + ApiClient.token());
        } catch (SecurityException se) {
            // if ApiClient exposes logout, use it; otherwise clear Session token
            Session.getInstance().setToken(null);
            new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING, "Session expired. Please log in again.").showAndWait();
            com.example.flashcard.SceneNavigator.switchScene((javafx.scene.Node) e.getSource(), com.example.flashcard.SceneNavigator.LOGIN, "Login");
        } catch (Exception ex) {
            new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                    ex.getMessage() == null ? "Failed to open Decks" : ex.getMessage()).showAndWait();
        }
    }

    private void loadKpis() {
        new Thread(() -> {
            try {
                HttpResponse<String> resp = ApiClient.http().send(
                        ApiClient.getAuthJson("/general/dashboard/kpis"),
                        java.net.http.HttpResponse.BodyHandlers.ofString()
                );
                Platform.runLater(() -> {
                    if (resp.statusCode() == 200) {
                        JSONObject o = new JSONObject(resp.body());
                        setText(kpiActiveSpaces, String.valueOf(o.optInt("active_spaces", 0)));
                        setText(kpiPendingQuizzes, String.valueOf(o.optInt("pending_quizzes", 0)));
                        setText(kpiUnreadMessages, String.valueOf(o.optInt("unread_messages", 0)));
                    } else {
                        setText(kpiActiveSpaces, "-");
                        setText(kpiPendingQuizzes, "-");
                        setText(kpiUnreadMessages, "-");
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    setText(kpiActiveSpaces, "-");
                    setText(kpiPendingQuizzes, "-");
                    setText(kpiUnreadMessages, "-");
                });
            }
        }).start();
    }

    private void loadSpaces() {
        new Thread(() -> {
            try {
                HttpResponse<String> resp = ApiClient.http().send(
                        ApiClient.getAuthJson("/general/dashboard/spaces"),
                        java.net.http.HttpResponse.BodyHandlers.ofString()
                );
                Platform.runLater(() -> {
                    if (resp.statusCode() == 200) {
                        JSONObject o = new JSONObject(resp.body());
                        renderSpaces(o.optJSONArray("decks"), o.optJSONArray("quizzes"));
                    } else {
                        showSpacesEmpty();
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(this::showSpacesEmpty);
            }
        }).start();
    }

    private void renderSpaces(JSONArray decks, JSONArray quizzes) {
        spacesRow.getChildren().clear();

        // Up to 6 items total; interleave decks and quizzes for variety
        int dLen = decks == null ? 0 : decks.length();
        int qLen = quizzes == null ? 0 : quizzes.length();
        int i = 0, j = 0, added = 0;

        while (added < 6 && (i < dLen || j < qLen)) {
            if (i < dLen) {
                JSONObject d = decks.getJSONObject(i++);
                spacesRow.getChildren().add(CardFactory.spaceCard(
                        d.optString("name", "Project"),
                        d.optString("description", ""),
                        "Active • Last Update: " + friendly(d.optString("updated_at")),
                        e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.FLASHDECK, "Flashcards")
                ));
                added++;
            }
            if (added >= 6) break;
            if (j < qLen) {
                JSONObject q = quizzes.getJSONObject(j++);
                spacesRow.getChildren().add(CardFactory.spaceCard(
                        q.optString("title", "Quiz Space"),
                        q.optString("description", ""),
                        "Active • Last Update: " + friendly(q.optString("updated_at")),
                        e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.QUIZZES, "Quizzes")
                ));
                added++;
            }
        }

        if (added == 0) showSpacesEmpty();
    }

    private void showSpacesEmpty() {
        spacesRow.getChildren().clear();
        spacesRow.getChildren().add(CardFactory.spaceEmpty(
                "No spaces yet.",
                e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.FLASHDECK, "Flashcards")
        ));
    }

    private void loadActivity() {
        if (activityListBox == null) return;
        new Thread(() -> {
            try {
                HttpResponse<String> resp = ApiClient.http().send(
                        ApiClient.getAuthJson("/general/dashboard/activity"),
                        java.net.http.HttpResponse.BodyHandlers.ofString()
                );
                Platform.runLater(() -> {
                    if (resp.statusCode() == 200) {
                        renderActivity(new JSONArray(resp.body()));
                    } else {
                        showNoActivity();
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(this::showNoActivity);
            }
        }).start();
    }

    private void renderActivity(JSONArray arr) {
        activityListBox.getChildren().clear();
        if (arr == null || arr.length() == 0) { showNoActivity(); return; }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject a = arr.getJSONObject(i);
            activityListBox.getChildren().add(CardFactory.activityRow(
                    a.optString("entity",""),
                    a.optString("target",""),
                    a.optString("when","")
            ));
        }
    }

    private void showNoActivity() {
        if (activityListBox != null) {
            activityListBox.getChildren().clear();
            activityListBox.getChildren().add(new Label("No recent activity."));
        }
    }

    private void setText(Label l, String v) {
        if (l != null) l.setText(v);
    }

    private String friendly(String iso) {
        if (iso == null || iso.isBlank()) return "—";
        return iso.replace('T', ' ').replace('Z', ' ');
    }

    /* ---------- Small UI card factory for this dashboard ---------- */
    static final class CardFactory {
        static VBox spaceCard(String title, String desc, String meta,
                              javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("space-card");
            Label t = new Label(title); t.getStyleClass().add("space-title");
            Label d = new Label(desc);  d.getStyleClass().add("space-desc");
            Label m = new Label(meta);  m.getStyleClass().add("space-meta");
            Button btn = new Button("View Space");
            btn.getStyleClass().add("space-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(t, d, m, btn);
            return box;
        }

        static VBox spaceEmpty(String text, javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("space-empty");
            Label l = new Label(text);
            Button btn = new Button("Create");
            btn.getStyleClass().add("space-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(l, btn);
            return box;
        }

        static HBox activityRow(String entity, String target, String when) {
            HBox row = new HBox(8);
            row.getStyleClass().add("activity-row");
            row.getChildren().addAll(new Label(entity + ":"), new Label(target), new Label(when));
            return row;
        }
    }
}
