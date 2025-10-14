package com.example.flashcard;

import com.example.flashcard.model.Deck;
import com.example.flashcard.rt.RealTimeClient;
import com.example.flashcard.service.DeckService;
import com.example.flashcard.service.http.HttpDeckService;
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

public final class FlashdeckController {

    // Top nav from FXML
    @FXML private Button dashboardNav, flashcardNav, quizzesNav, noteNav, messagingNav;
    @FXML private HBox dashboardButton;
    @FXML private HBox notesButton;
    @FXML private HBox quizzesButton;
    @FXML private HBox messagingButton;

    // Main grid from FXML
    @FXML private GridPane deckGrid;

    // Services
    private DeckService deckService;

    // State + realtime
    private final List<Deck> decks = new ArrayList<>();
    private RealTimeClient rt;
    private boolean rtConnected = false;

    @FXML
    private void initialize() {
        // Wire top nav
        if (dashboardNav != null)
            dashboardNav.setOnAction(e -> {
                var s = Session.getInstance();
                // Prefer role from session; if missing, derive from JWT payload once
                if (s.getRole() == null || s.getRole().isBlank()) {
                    s.applyRoleFromTokenIfMissing();
                }
                boolean isGuardian = s.isRole("Guardian");

                javafx.scene.Node src = (javafx.scene.Node) e.getSource();
                if (isGuardian) {
                    SceneNavigator.switchScene(src, SceneNavigator.GUARDIAN_DASHBOARD, "Dashboard");
                } else {
                    SceneNavigator.switchScene(src, SceneNavigator.GENERAL_DASHBOARD, "Dashboard");
                }
            });

        if (flashcardNav != null) flashcardNav.setOnAction(e -> {}); // already here
        if (quizzesNav != null) quizzesNav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.QUIZZES, "Quizzes"));
        if (noteNav != null) noteNav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.NOTE, "Notes"));
        if (messagingNav != null) messagingNav.setOnAction(e -> SceneNavigator.switchScene((Node)e.getSource(), SceneNavigator.MESSAGING, "Messaging"));

        //side bar
        if (notesButton != null) {
            notesButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(notesButton, SceneNavigator.NOTE, "Notes"));
        }

        if (quizzesButton != null) {
            quizzesButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(quizzesButton, SceneNavigator.QUIZZES, "Quizzes"));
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
        deckService = new HttpDeckService(http, om, base, token);

        loadAsync();
        ensureRtConnected();
    }

    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new RealTimeClient();
        rt.connect(ApiClient.baseUrl());

        // Deck create/update/delete
        rt.on("deck:changed", args -> {
            org.json.JSONObject evt = (org.json.JSONObject) args[0];
            Platform.runLater(() -> applyDeckEvent(evt));
        });

        // Flashcard create/update/delete to adjust counts
        rt.on("flashcard:changed", args -> {
            org.json.JSONObject evt = (org.json.JSONObject) args[0];
            Platform.runLater(() -> applyFlashcardEvent(evt));
        });

        rtConnected = true;
    }

    private void applyDeckEvent(org.json.JSONObject evt) {
        String type = evt.optString("type");
        switch (type) {
            case "created" -> {
                org.json.JSONObject j = evt.optJSONObject("deck");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                String aud = j.optString("audience", "general_users");
                if (!"general_users".equals(aud)) return; // show only public-general
                for (var d : decks) if (id.equals(d.getId())) return; // de-dup
                Deck d = new Deck();
                d.setId(id);
                d.setName(j.optString("name", ""));
                d.setDescription(j.optString("description", ""));
                d.setAudience(aud);
                d.setCardCount(j.optInt("cardCount", 0));
                decks.add(0, d);
                rerender();
            }
            case "updated" -> {
                org.json.JSONObject j = evt.optJSONObject("deck");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                for (int i = 0; i < decks.size(); i++) {
                    if (id.equals(decks.get(i).getId())) {
                        Deck d = decks.get(i);
                        String aud = j.optString("audience", d.getAudience());
                        if (!"general_users".equals(aud)) {
                            decks.remove(i);
                            rerender();
                            return;
                        }
                        d.setName(j.optString("name", d.getName()));
                        d.setDescription(j.optString("description", d.getDescription()));
                        d.setAudience(aud);
                        d.setCardCount(j.optInt("cardCount", d.getCardCount()));
                        decks.remove(i);
                        decks.add(0, d); // bump updated to top
                        break;
                    }
                }
                rerender();
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                decks.removeIf(d -> id.equals(d.getId()));
                rerender();
            }
        }
    }

    private void applyFlashcardEvent(org.json.JSONObject evt) {
        String type = evt.optString("type");
        String deckId = String.valueOf(evt.opt("deckId"));
        if (deckId == null || deckId.isBlank()) return;
        for (int i = 0; i < decks.size(); i++) {
            if (deckId.equals(decks.get(i).getId())) {
                Deck d = decks.get(i);
                int c = d.getCardCount();
                switch (type) {
                    case "created" -> d.setCardCount(c + 1);
                    case "deleted" -> d.setCardCount(Math.max(0, c - 1));
                    case "updated" -> { /* no-op for count */ }
                }
                decks.set(i, d);
                break;
            }
        }
        rerender();
    }

    private void loadAsync() {
        deckGrid.getChildren().clear();
        CompletableFuture
                .supplyAsync(() -> {
                    try {
                        // Public browse like the quiz page (server route: /decks/public?audience=general_users)
                        return deckService.listPublicGeneral();
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .whenComplete((list, err) -> Platform.runLater(() -> {
                    if (err != null) {
                        addError("Failed to load decks: " + err.getMessage());
                        if (err instanceof SecurityException || (err.getCause() instanceof SecurityException)) {
                            SceneNavigator.switchScene(deckGrid, SceneNavigator.LOGIN, "Login");
                        }
                        return;
                    }
                    decks.clear();
                    decks.addAll(list); // already general_users from the server
                    rerender();
                }));
    }

    private void rerender() {
        deckGrid.getChildren().clear();
        int col = 0, row = 0, cols = 3;
        for (Deck d : decks) {
            VBox card = cardFor(d);
            deckGrid.add(card, col, row);
            col++; if (col >= cols) { col = 0; row++; }
        }
    }

    private VBox cardFor(Deck d) {
        VBox card = new VBox(10);
        card.getStyleClass().add("deck-card");
        card.setPrefSize(320, 170);

        HBox header = new HBox();
        Label title = new Label(d.getName() == null ? "Untitled Deck" : d.getName());
        title.getStyleClass().add("deck-title");
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        Label info = new Label("ⓘ"); info.getStyleClass().add("deck-info");
        header.getChildren().addAll(title, spacer, info);

        VBox meta = new VBox(4);
        Label audience = new Label("Audience: " + (d.getAudience() == null ? "-" : d.getAudience()));
        audience.getStyleClass().add("deck-meta");
        Label count = new Label(d.getCardCount() + " Cards");
        count.getStyleClass().add("deck-meta");
        meta.getChildren().addAll(audience, count);

        Button open = new Button("Read");
        open.getStyleClass().add("primary-btn");
        open.setPrefHeight(34);
        open.setOnAction(e -> openGeneralReader((Node) e.getSource(), d));

        card.getChildren().addAll(header, meta, open);
        VBox.setMargin(card, new Insets(0));
        return card;
    }

    private void openGeneralReader(Node from, Deck d) {
        try {
            var url = SceneNavigator.class.getResource(SceneNavigator.GENERAL_FLASHCARD);
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            // Expected: a GeneralFlashcardController that accepts deck context
            var controller = loader.getController();
            if (controller instanceof GeneralFlashcardController c) {
                c.setContext(d.getId(), d.getName()); // typical minimal context for a read-only view
            }

            SceneNavigator.switchScene(from, root, d.getName() == null ? "Flashcards" : "Flashcards: " + d.getName());
        } catch (Exception ex) {
            ex.printStackTrace();
            addError("Failed to open deck: " + ex.getMessage());
        }
    }

    private void addError(String message) {
        VBox card = new VBox(6);
        card.getStyleClass().add("card");
        Label l = new Label(message == null ? "Unknown error" : message);
        l.getStyleClass().add("muted");
        card.getChildren().add(l);
        deckGrid.add(card, 0, 0);
    }
}
