package com.example.flashcard;

import com.example.flashcard.model.Deck;
import com.example.flashcard.rt.RealTimeClient;
import com.example.flashcard.service.DeckService;
import com.example.flashcard.service.http.HttpKidsDeckService;
import com.example.flashcard.util.RandomIconPool;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class KidsLibraryController {

    @FXML private GridPane grid;
    @FXML private Button achievementButton;
    @FXML private HBox logout;

    private DeckService deckService;
    private final List<Deck> kidsDecks = new ArrayList<>();
    private RealTimeClient rt;
    private boolean rtOn = false;

    public void setDeckService(DeckService svc) { this.deckService = svc; }

    @FXML
    private void initialize() {
        if (deckService == null) {
            HttpClient http = ApiClient.http();
            ObjectMapper om = new ObjectMapper();
            String base = ApiClient.baseUrl();
            Supplier<String> token = ApiClient::token;
            deckService = new HttpKidsDeckService(http, om, base, token);
        }

        if(achievementButton != null){
            achievementButton.setOnAction(e -> SceneNavigator.switchScene(achievementButton,
                    SceneNavigator.ACHIEVEMENTS, "Achievements"));
        }

        if(logout != null){
            logout.setOnMouseClicked(e -> SceneNavigator.switchScene(logout, SceneNavigator.LOGIN, "login") );
        }
        ensureRt();
        loadAsync();
    }

    private void ensureRt() {
        if (rtOn) return;
        rt = new RealTimeClient();
        rt.connect(ApiClient.baseUrl());
        rt.on("deck:changed", args -> Platform.runLater(this::loadAsync));
        rtOn = true;
    }

    public void refresh() { loadAsync(); }

    private void loadAsync() {
        grid.getChildren().clear();
        tileMessage("Loading kids decks...");
        new Thread(() -> {
            try {
                List<Deck> list;
                if (deckService instanceof HttpKidsDeckService svc) {
                    list = svc.listPublicKids();
                } else {
                    // Fallback: use listMine but Kids service should provide listPublicKids
                    list = deckService.listMine();
                }
                Platform.runLater(() -> {
                    kidsDecks.clear();
                    kidsDecks.addAll(list == null ? List.of() : list);
                    render();
                });
            } catch (SecurityException se) {
                Platform.runLater(() ->
                        SceneNavigator.switchScene(grid, SceneNavigator.LOGIN, "Login"));
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    grid.getChildren().clear();
                    tileError("Failed to load kids decks: " + safe(ex.getMessage()));
                });
            }
        }, "kids-decks-load").start();
    }

    private void render() {
        grid.getChildren().clear();
        int col = 0, row = 0, maxCols = 3;
        for (Deck d : kidsDecks) {
            VBox tile = buildTile(d);
            grid.add(tile, col, row);
            col++;
            if (col == maxCols) { col = 0; row++; }
        }
        if (kidsDecks.isEmpty()) tileMessage("No kids decks yet.");
    }

    private VBox buildTile(Deck d) {
        VBox box = new VBox(8);
        box.getStyleClass().add("subject-card");
        box.setAlignment(Pos.CENTER);
        box.setPrefSize(216, 134);
        box.setAccessibleRole(javafx.scene.AccessibleRole.BUTTON);

        ImageView icon = new ImageView();
        icon.getStyleClass().add("subject-icon");
        icon.setFitWidth(40);
        icon.setFitHeight(40);
        icon.setPreserveRatio(true);
        icon.setImage(RandomIconPool.randomImage());

        Label name = new Label(safe(d.getName()));
        name.getStyleClass().add("subject-label");

        box.getChildren().addAll(icon, name);
        box.setOnMouseClicked(e -> openDeck((Node) e.getSource(), d));
        return box;
    }

    private void openDeck(Node src, Deck d) {
        if (d == null || d.getId() == null) { tileError("Invalid deck"); return; }
        try {
            var url = SceneNavigator.class.getResource(SceneNavigator.KID_FLASHCARD);
            if (url == null) throw new IllegalStateException("KID_FLASHCARD FXML not found");
            ContextBus.setDeckContext(d.getId(), safe(d.getName()));
            SceneNavigator.switchScene(src, SceneNavigator.KID_FLASHCARD, "Kids Flashcards: " + safe(d.getName()));
        } catch (Exception ex) {
            System.out.println(ex.getMessage());
            tileError("Open deck failed: " + safe(ex.getMessage()));
        }
    }

    private void tileMessage(String msg) {
        VBox tile = new VBox(6);
        tile.setAlignment(Pos.CENTER);
        Label l = new Label(safe(msg));
        l.getStyleClass().add("muted");
        tile.getChildren().add(l);
        grid.add(tile, 0, 0);
    }

    private void tileError(String msg) {
        VBox tile = new VBox(6);
        tile.setAlignment(Pos.CENTER);
        Label l = new Label(safe(msg));
        l.getStyleClass().add("error-text");
        tile.getChildren().add(l);
        grid.add(tile, 0, 0);
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
