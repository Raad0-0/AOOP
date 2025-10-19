package com.example.flashcard;

import com.example.flashcard.service.http.HttpDeckService;
import com.example.flashcard.service.http.HttpFlashcardService;
import com.example.flashcard.service.http.HttpQuizDeckService;
import com.example.flashcard.service.http.HttpQuizQuestionService;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.http.HttpResponse;
import java.util.UUID;

public class GuardianDashboardController {

    @FXML
    private Label welcomeName;
    // KPI labels
    @FXML
    private Label kpiNotesValue;
    @FXML
    private Label kpiDecksValue;
    @FXML
    private Label kpiQuizzesValue;

    // Nav / actions
    @FXML
    private Button profileImageButton;
    @FXML
    private HBox noteButton;
    @FXML
    private HBox flashcardButton;
    @FXML
    private HBox quizzesButton;
    @FXML
    private Button logoutButton;
    @FXML
    private HBox messagingButton;

    // Recent rows (must match FXML ids)
    @FXML
    private HBox recentNotesRow;
    @FXML
    private HBox recentDecksRow;
    @FXML
    private HBox recentQuizzesRow;

    //quick access
    @FXML
    private Button manageNoteButton;

    @FXML
    private Button manageDeckButton;

    @FXML
    private Button manageQuizButton;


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

        // Early guard (token may be null only before login)
        wireNav();
        loadKpis();
        loadRecents();
    }

    /* ----------------- Nav ----------------- */
    private void wireNav() {
        if (noteButton != null) noteButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.NOTE, "Notes"));
        if (flashcardButton != null) flashcardButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.FLASHDECK, "Flashcards"));
        if (quizzesButton != null) quizzesButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.QUIZZES, "Quizzes"));
        if (messagingButton != null) messagingButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.MESSAGING, "Messaging"));
        if (profileImageButton != null) profileImageButton.setOnAction(e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.GUARDIAN_DASHBOARD, "Guardian Dashboard"));
        if (logoutButton != null) logoutButton.setOnAction(e -> {
            Session.getInstance().setToken(null);
            SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.LOGIN, "Login");
        });
        if (manageNoteButton != null) manageNoteButton.setOnMouseClicked(e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.NOTE, "Notes"));

        if (manageDeckButton != null) manageDeckButton.setOnAction(this::openDecks);

        if (manageQuizButton != null) manageQuizButton.setOnAction(this::openQuizzes);


    }

    private void openQuizzes(javafx.event.ActionEvent e) {
        try {
            System.out.println("JWT in Session = " + ApiClient.token());
            var http = ApiClient.http();
            var om = new com.fasterxml.jackson.databind.ObjectMapper();
            String baseUrl = ApiClient.baseUrl();
            java.util.function.Supplier<String> token = ApiClient::token;

            var quizService = new HttpQuizDeckService(http, om, baseUrl, token);
            var questionService = new HttpQuizQuestionService(http, om, baseUrl, token);

            var url = SceneNavigator.class.getResource("/com/example/flashcard/quiz-decks.fxml");
            if (url == null) throw new IllegalStateException("Missing FXML: /com/example/flashcard/quiz-decks.fxml");
            var loader = new FXMLLoader(url);
            Parent root = loader.load();
            var controller = (QuizDecksController) loader.getController();
            java.util.UUID userId = null; // not required; JWT scopes queries
            controller.setServices(quizService, questionService, userId);

            SceneNavigator.switchScene((Node) e.getSource(), root, "Manage Quizzes");
        } catch (SecurityException se) {
            Session.getInstance().setToken(null);
            new Alert(Alert.AlertType.WARNING, "Session expired. Please log in again.").showAndWait();
            SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.LOGIN, "Login");
        } catch (Exception ex) {
            new Alert(Alert.AlertType.ERROR, ex.getMessage() == null ? "Failed to open Quizzes" : ex.getMessage()).showAndWait();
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



    /* ----------------- KPIs ----------------- */
    private void loadKpis() {
        new Thread(() -> {
            try {
                HttpResponse<String> resp = ApiClient.http().send(
                        ApiClient.getAuthJson("/guardian/dashboard/kpis"),
                        java.net.http.HttpResponse.BodyHandlers.ofString()
                );
                Platform.runLater(() -> {
                    if (resp.statusCode() == 200) {
                        JSONObject o = new JSONObject(resp.body());
                        setText(kpiNotesValue, String.valueOf(o.optInt("notes_total", 0)));
                        setText(kpiDecksValue, String.valueOf(o.optInt("decks_total", 0)));
                        setText(kpiQuizzesValue, String.valueOf(o.optInt("quizzes_total", 0)));
                    } else {
                        setText(kpiNotesValue, "-");
                        setText(kpiDecksValue, "-");
                        setText(kpiQuizzesValue, "-");
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    setText(kpiNotesValue, "-");
                    setText(kpiDecksValue, "-");
                    setText(kpiQuizzesValue, "-");
                });
            }
        }).start();
    }

    /* ----------------- Recents (showcase) ----------------- */
    private void loadRecents() {
        new Thread(() -> {
            try {
                HttpResponse<String> resp = ApiClient.http().send(
                        ApiClient.getAuthJson("/guardian/dashboard/recents"),
                        java.net.http.HttpResponse.BodyHandlers.ofString()
                );
                Platform.runLater(() -> {
                    if (resp.statusCode() == 200) {
                        JSONObject o = new JSONObject(resp.body());
                        renderRecentNotes(o.optJSONArray("notes"));
                        renderRecentDecks(o.optJSONArray("decks"));
                        renderRecentQuizzes(o.optJSONArray("quizzes"));
                    } else {
                        showEmptyNotes();
                        showEmptyDecks();
                        showEmptyQuizzes();
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showEmptyNotes();
                    showEmptyDecks();
                    showEmptyQuizzes();
                });
            }
        }).start();
    }

    /* ---- Notes ---- */
    private void renderRecentNotes(JSONArray arr) {
        recentNotesRow.getChildren().clear();
        if (arr == null || arr.length() == 0) {
            showEmptyNotes();
            return;
        }

        for (int i = 0; i < arr.length(); i++) {
            JSONObject n = arr.getJSONObject(i);
            VBox card = Cards.noteCard(
                    "Advanced React Hooks", // showcase title; not linking to specific item
                    n.optString("preview", "No preview available."),
                    "Created: " + friendly(n.optString("created_at")) +
                            " • Last Edited: " + friendly(n.optString("updated_at")),
                    e -> SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.NOTE, "Notes")
            );
            recentNotesRow.getChildren().add(card);
        }
    }

    private void showEmptyNotes() {
        recentNotesRow.getChildren().clear();
        recentNotesRow.getChildren().add(Cards.emptyMini("No recent notes.", e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.NOTE, "Notes")));
    }

    /* ---- Decks ---- */
    private void renderRecentDecks(JSONArray arr) {
        recentDecksRow.getChildren().clear();
        if (arr == null || arr.length() == 0) {
            showEmptyDecks();
            return;
        }

        for (int i = 0; i < arr.length(); i++) {
            JSONObject d = arr.getJSONObject(i);
            VBox card = Cards.deckCard(
                    d.optString("name", "Deck"),
                    d.optString("subject", "General"),
                    d.optString("description", ""),
                    "Last Reviewed: " + friendly(d.optString("updated_at")),
                    e -> SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.FLASHDECK, "Flashcards")
            );
            recentDecksRow.getChildren().add(card);
        }
    }

    private void showEmptyDecks() {
        recentDecksRow.getChildren().clear();
        recentDecksRow.getChildren().add(Cards.emptyMini("No recent decks.", e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.FLASHDECK, "Flashcards")));
    }

    /* ---- Quizzes ---- */
    private void renderRecentQuizzes(JSONArray arr) {
        recentQuizzesRow.getChildren().clear();
        if (arr == null || arr.length() == 0) {
            showEmptyQuizzes();
            return;
        }

        for (int i = 0; i < arr.length(); i++) {
            JSONObject q = arr.getJSONObject(i);
            VBox card = Cards.quizCard(
                    q.optString("title", "Quiz"),
                    q.optString("description", ""),
                    "Updated: " + friendly(q.optString("updated_at")),
                    e -> SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.QUIZZES, "Quizzes")
            );
            recentQuizzesRow.getChildren().add(card);
        }
    }

    private void showEmptyQuizzes() {
        recentQuizzesRow.getChildren().clear();
        recentQuizzesRow.getChildren().add(Cards.emptyMini("No recent quizzes.", e ->
                SceneNavigator.switchScene((Node) e.getSource(), SceneNavigator.QUIZZES, "Quizzes")));
    }

    /* ----------------- Helpers ----------------- */
    private void setText(Label l, String v) {
        if (l != null) l.setText(v);
    }

    private String friendly(String iso) {
        if (iso == null || iso.isBlank()) return "—";
        // Keep simple; a richer relative time can be added later
        return iso.replace('T', ' ').replace('Z', ' ');
    }

    /* ----------------- Mini UI factory ----------------- */
    static final class Cards {
        static VBox noteCard(String title, String preview, String meta, javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("recent-card");
            Label t = new Label(title);
            t.getStyleClass().add("recent-title");
            Label p = new Label(preview);
            p.getStyleClass().add("recent-text");
            Label m = new Label(meta);
            m.getStyleClass().add("recent-meta");
            Button btn = new Button("Go to Note  →");
            btn.getStyleClass().add("recent-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(t, p, m, btn);
            return box;
        }

        static VBox deckCard(String name, String subject, String desc, String meta, javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("recent-card");
            Label n = new Label(name);
            n.getStyleClass().add("recent-title");
            Label s = new Label(subject);
            s.getStyleClass().add("recent-subject");
            Label d = new Label(desc);
            d.getStyleClass().add("recent-text");
            Label m = new Label(meta);
            m.getStyleClass().add("recent-meta");
            Button btn = new Button("Go to Flashcard Deck  →");
            btn.getStyleClass().add("recent-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(n, s, d, m, btn);
            return box;
        }

        static VBox quizCard(String title, String desc, String meta, javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("recent-card");
            Label t = new Label(title);
            t.getStyleClass().add("recent-title");
            Label d = new Label(desc);
            d.getStyleClass().add("recent-text");
            Label m = new Label(meta);
            m.getStyleClass().add("recent-meta");
            Button btn = new Button("Go to Quizzes  →");
            btn.getStyleClass().add("recent-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(t, d, m, btn);
            return box;
        }

        static VBox emptyMini(String text, javafx.event.EventHandler<javafx.event.ActionEvent> action) {
            VBox box = new VBox(6);
            box.getStyleClass().add("recent-empty");
            Label l = new Label(text);
            Button btn = new Button("Create");
            btn.getStyleClass().add("recent-btn");
            btn.setOnAction(action);
            box.getChildren().addAll(l, btn);
            return box;
        }
    }
}
