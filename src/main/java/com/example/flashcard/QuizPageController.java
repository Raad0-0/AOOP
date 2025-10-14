package com.example.flashcard;

import com.example.flashcard.model.QuizDeck;
import com.example.flashcard.rt.RealTimeClient;
import com.example.flashcard.service.QuizDeckService;
import com.example.flashcard.service.http.HttpQuizDeckService;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class QuizPageController {

    // RT
    private RealTimeClient rt;
    private boolean rtConnected = false;

    @FXML private GridPane quizGrid;
    @FXML private Button flashcardNav, messagingNav, notenav;
    @FXML
    private Button dashboardNav;
    @FXML private HBox dashboardButton;
    @FXML private HBox flashcardButton;
    @FXML private HBox notesButton;
    @FXML private HBox messagingButton;


    private QuizDeckService quizService;

    // Keep a local list so rerendering is simple
    private final List<QuizDeck> decks = new ArrayList<>();

    @FXML
    private void initialize() {
        // Wire nav
        if (flashcardNav != null) flashcardNav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.FLASHDECK, "Flashcards"));
        if (messagingNav != null) messagingNav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.MESSAGING, "Messaging"));
        if (notenav != null) notenav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.NOTE, "My Notes"));
        if (dashboardNav != null)
            dashboardNav.setOnAction(e -> {
                var s = Session.getInstance();
                // Prefer role from session; if missing, derive from JWT payload once
                if (s.getRole() == null || s.getRole().isBlank()) {
                    s.applyRoleFromTokenIfMissing();
                }
                boolean isGuardian = s.isRole("guardian");

                javafx.scene.Node src = (javafx.scene.Node) e.getSource();
                if (isGuardian) {
                    SceneNavigator.switchScene(src, SceneNavigator.GUARDIAN_DASHBOARD, "Dashboard");
                } else {
                    SceneNavigator.switchScene(src, SceneNavigator.GENERAL_DASHBOARD, "Dashboard");
                }
            });

        //sidebar
        if (flashcardButton != null) {
            flashcardButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(flashcardButton, SceneNavigator.FLASHDECK, "Flashcards"));
        }

        if (notesButton != null) {
            notesButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(notesButton, SceneNavigator.NOTE, "Quizzes"));
        }

        if (messagingButton != null) {
            messagingButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(messagingButton, SceneNavigator.MESSAGING, "Messaging"));
        }

        if(dashboardButton != null){

            var s = Session.getInstance();
            // Prefer role from session; if missing, derive from JWT payload once
            if (s.getRole() == null || s.getRole().isBlank()) {
                s.applyRoleFromTokenIfMissing();
            }
            boolean isGuardian = s.isRole("Guardian");

            javafx.scene.Node src = dashboardButton;
            if (isGuardian) {
                dashboardButton.setOnMouseClicked(e->
                        SceneNavigator.switchScene(src, SceneNavigator.GUARDIAN_DASHBOARD, "Dashboard"));
            } else {
                dashboardButton.setOnMouseClicked(e->
                        SceneNavigator.switchScene(src, SceneNavigator.GENERAL_DASHBOARD, "Dashboard"));
            }

        }


        // HTTP service
        HttpClient http = ApiClient.http();
        ObjectMapper om = new ObjectMapper();
        String base = ApiClient.baseUrl();
        Supplier<String> token = ApiClient::token;
        quizService = new HttpQuizDeckService(http, om, base, token);

        // initial load + RT
        loadAsync();
        ensureRtConnected();
    }

    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new RealTimeClient();
        rt.connect(ApiClient.baseUrl());

        rt.on("quiz:changed", args -> {
            org.json.JSONObject evt = (org.json.JSONObject) args[0];
            Platform.runLater(() -> applyQuizEvent(evt));
        });

        rtConnected = true;
    }

    private void applyQuizEvent(org.json.JSONObject evt) {
        String type = evt.optString("type");
        switch (type) {
            case "created" -> {
                org.json.JSONObject j = evt.optJSONObject("quiz");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                // de-dup guard
                for (var d : decks) if (id.equals(d.getId())) return;

                QuizDeck q = new QuizDeck();
                q.setId(id);
                q.setTitle(j.optString("title", ""));
                q.setDescription(j.optString("description", ""));
                q.setQuestionCount(j.optInt("questionCount", 0));
                decks.add(0, q);
                rerender();
            }
            case "updated" -> {
                org.json.JSONObject j = evt.optJSONObject("quiz");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                for (int i = 0; i < decks.size(); i++) {
                    if (id.equals(decks.get(i).getId())) {
                        QuizDeck q = decks.get(i);
                        q.setTitle(j.optString("title", q.getTitle()));
                        q.setDescription(j.optString("description", q.getDescription()));
                        q.setQuestionCount(j.optInt("questionCount", q.getQuestionCount()));
                        // optional: move updated to top
                        decks.remove(i);
                        decks.add(0, q);
                        break;
                    }
                }
                rerender();
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                decks.removeIf(q -> id.equals(q.getId()));
                rerender();
            }
        }
    }

    private void loadAsync() {
        quizGrid.getChildren().clear();
        CompletableFuture
                .supplyAsync(() -> {
                    try { return quizService.listAll(); }
                    catch (SecurityException se) { throw se; }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                })
                .whenComplete((list, err) -> Platform.runLater(() -> {
                    if (err != null) {
                        addError("Failed to load quizzes: " + err.getMessage());
                        if (err instanceof SecurityException || err.getCause() instanceof SecurityException) {
                            SceneNavigator.switchScene(quizGrid, SceneNavigator.LOGIN, "Login");
                        }
                        return;
                    }
                    decks.clear();
                    decks.addAll(list);
                    rerender();
                }));
    }

    private void rerender() {
        quizGrid.getChildren().clear();
        int col = 0, row = 0, cols = 3;
        for (QuizDeck q : decks) {
            VBox card = cardFor(q);
            quizGrid.add(card, col, row);
            col++; if (col >= cols) { col = 0; row++; }
        }
    }

    private VBox cardFor(QuizDeck q) {
        VBox card = new VBox(10);
        card.getStyleClass().add("quiz-card");
        card.setPrefSize(320, 170);

        HBox header = new HBox();
        Label title = new Label(q.getTitle() == null ? "Untitled Quiz" : q.getTitle());
        title.getStyleClass().add("quiz-title");
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        Label info = new Label("ⓘ"); info.getStyleClass().add("quiz-info");
        header.getChildren().addAll(title, spacer, info);

        VBox meta = new VBox(4);
        Label status = new Label("Available");
        status.getStyleClass().add("quiz-meta");
        Label count = new Label(q.getQuestionCount() + " Questions");
        count.getStyleClass().add("quiz-meta");
        meta.getChildren().addAll(status, count);

        Button start = new Button("Start Quiz");
        start.getStyleClass().add("primary-btn");
        start.setPrefHeight(34);
        start.setOnAction(e -> {
            try {
                var url = SceneNavigator.class.getResource(SceneNavigator.QUIZ_TAKING);
                FXMLLoader loader = new FXMLLoader(url);
                Parent root = loader.load();
                QuizTakingController c = loader.getController();
                c.setContext(q.getId(), q.getTitle());
                SceneNavigator.switchScene((Node) e.getSource(), root, "Quiz");
            } catch (Exception ex) {
                ex.printStackTrace();
                addError("Failed to open quiz: " + ex.getMessage());
            }
        });

        card.getChildren().addAll(header, meta, start);
        VBox.setMargin(card, new Insets(0));
        return card;
    }

    private void addError(String message) {
        VBox card = new VBox(6);
        card.getStyleClass().add("card");
        Label l = new Label(message == null ? "Unknown error" : message);
        l.getStyleClass().add("muted");
        card.getChildren().add(l);
        quizGrid.add(card, 0, 0);
    }
}
