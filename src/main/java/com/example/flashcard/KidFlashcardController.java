package com.example.flashcard;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.service.FlashcardService;
import com.example.flashcard.service.http.HttpFlashcardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Point3D;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.json.JSONObject;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class KidFlashcardController {

    @FXML private Label deckTitle;
    @FXML private Label cardPositionLabel;
    @FXML private StackPane celebratePane;

    @FXML private ImageView frontImage;
    @FXML private Label frontText;
    @FXML private ImageView backImage;
    @FXML private Label backText;

    @FXML private Button prevBtn;
    @FXML private Button flipBtn;
    @FXML private Button nextBtn;
    @FXML private Button exitButton;

    @FXML private ProgressBar progressBar;
    @FXML private StackPane flipInner;

    @FXML private Label hudLevel;
    @FXML private Label hudStreak;

    private String deckId;
    private String deckName;

    private int xpToday = 0;
    private int streak = 0;
    private boolean[] seenCard;

    private final List<Flashcard> cards = new ArrayList<>();
    private int index = 0;
    private boolean showingFront = true;

    private FlashcardService flashcardService;

    private static final String DEFAULT_IMAGE = KidFlashcardController.class.getResource("/com/example/flashcard/Style/logo/generated-image (1).png").toExternalForm();
    private static final String DEFAULT_Q_IMAGE = GeneralFlashcardController.class.getResource("/com/example/flashcard/Style/logo/kid question.png").toExternalForm();
    private static final String DEFAULT_A_IMAGE = GeneralFlashcardController.class.getResource("/com/example/flashcard/Style/logo/answer.png").toExternalForm();

    private static final Duration TURN_PHASE = Duration.millis(160);
    private static final Duration FLIP_PHASE = Duration.millis(160);
    private static final Interpolator EASE = Interpolator.SPLINE(0.2, 0.7, 0.1, 1);

    @FXML
    private void initialize() {
        if (flipBtn != null) flipBtn.setOnAction(e -> onFlip());
        if (nextBtn != null) nextBtn.setOnAction(e -> next());
        if (prevBtn != null) prevBtn.setOnAction(e -> prev());
        if (exitButton != null) exitButton.setOnAction(e -> SceneNavigator.switchScene(exitButton, SceneNavigator.KID_LIBRARY, "Library"));

        if (flashcardService == null) {
            HttpClient http = ApiClient.http();
            ObjectMapper om = new ObjectMapper();
            String base = ApiClient.baseUrl();
            Supplier<String> token = ApiClient::token;
            flashcardService = new HttpFlashcardService(http, om, base, token);
        }

        if (flipInner != null && !flipInner.getStyleClass().contains("front-state")) {
            flipInner.getStyleClass().add("front-state");
            setFacesVisibility(true);
        }

        if (deckId == null) {
            String id = ContextBus.consumeDeckId();
            String nm = ContextBus.consumeDeckName();
            if (id != null) setContext(id, nm);
        }

        loadSummary();
    }

    public void setContext(String deckId, String deckName) {
        this.deckId = deckId;
        this.deckName = deckName == null ? "" : deckName;
        if (deckTitle != null) deckTitle.setText(this.deckName.isBlank() ? "Kids Flashcards" : this.deckName);
        loadAsync();
    }

    private void loadAsync() {
        CompletableFuture
                .supplyAsync(() -> {
                    try {
                        if (flashcardService instanceof HttpFlashcardService h) {
                            return h.listByDeckKidsPublicStr(deckId);
                        }
                        return flashcardService.listByDeckStr(deckId);
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .whenComplete((list, err) -> Platform.runLater(() -> {
                    if (err != null) {
                        cards.clear();
                        index = 0;
                        showError("Failed to load deck.");
                        render();
                        return;
                    }
                    cards.clear();
                    cards.addAll(list == null ? List.of() : list);
                    index = 0;
                    showingFront = true;
                    seenCard = new boolean[cards.size()];
                    render();
                }));
    }

    private void render() {
        showingFront = true;
        if (flipInner != null) {
            flipInner.getStyleClass().removeAll("front-state", "back-state");
            flipInner.getStyleClass().add("front-state");
            setFacesVisibility(true);
        }

        if (cards.isEmpty()) {
            safeClear(frontImage);
            safeClear(backImage);
            if (frontText != null) { frontText.setText(""); frontText.setVisible(true); }
            if (backText  != null) { backText.setText("");  backText.setVisible(true); }
            updateCardPosition();
            setFacesVisibility(true);
            return;
        }

        Flashcard c = cards.get(index);

        String frontT = ns(c.getTerm());
        String backT  = ns(c.getDefinition());
        if (frontText != null) { frontText.setText(frontT.isBlank() ? "Let's Learn!" : frontT); frontText.setVisible(true); frontText.setManaged(true);}
        if (backText  != null) { backText.setText(backT.isBlank()  ? "Great Job!" : backT);   backText.setVisible(true); backText.setManaged(true);}

        String qUrl = ns(c.getQuestionMediaUrl());
        String aUrl = ns(c.getAnswerMediaUrl());
        setImage(frontImage, qUrl.isBlank() ? DEFAULT_Q_IMAGE : qUrl);
        setImage(backImage,  aUrl.isBlank() ? DEFAULT_A_IMAGE : aUrl);

        setFacesVisibility(showingFront);

        if (prevBtn != null) prevBtn.setDisable(index <= 0);
        if (nextBtn != null) nextBtn.setDisable(index >= cards.size() - 1);
        updateCardPosition();
    }

    private void onFlip() {
        if (cards.isEmpty() || flipInner == null) return;

        flipBtn.setDisable(true);

        var toEdge = new RotateTransition(FLIP_PHASE, flipInner);
        toEdge.setAxis(new Point3D(1, 0, 0)); // rotateX
        toEdge.setToAngle(90);
        toEdge.setInterpolator(EASE);

        toEdge.setOnFinished(ev -> {
            showingFront = !showingFront;
            if (!seenCard[index]) {
                seenCard[index] = true;
                xpToday += 5;
                if (hudLevel != null) animateLabelXP(hudLevel, xpToday);
                reportProgress(5, "Flipped card " + (index + 1) + " in deck " + deckName);
            }

            setFacesVisibility(showingFront);

            var backToFlat = new RotateTransition(FLIP_PHASE, flipInner);
            backToFlat.setAxis(new Point3D(1, 0, 0));
            backToFlat.setToAngle(0);
            backToFlat.setInterpolator(EASE);
            backToFlat.setOnFinished(ev2 -> flipBtn.setDisable(false));
            backToFlat.play();
        });

        toEdge.play();
    }


    private void next() {
        if (index < cards.size() - 1) {
            animatePageTurnNext(() -> {
                index++;
                showingFront = true;
                render();
                if (index == cards.size() - 1 && allCardsSeen()) {
                    xpToday += 20;
                    animateLabelXP(hudLevel, xpToday);
                    streak++;
                    hudStreak.setText("🔥 " + streak + "-day streak");
                    showConfetti();
                    reportDeckComplete();
                }
            });
        }
    }

    private void prev() {
        if (index > 0) {
            animatePageTurnPrev(() -> {
                index--;
                showingFront = true;
                render();
            });
        }
    }

    private void animatePageTurnNext(Runnable swapContent) {
        if (flipInner == null) { swapContent.run(); return; }

        var phase1 = new RotateTransition(TURN_PHASE, flipInner);
        phase1.setAxis(new Point3D(0, 1, 0)); // rotateY
        phase1.setToAngle(-90);
        phase1.setInterpolator(EASE);

        phase1.setOnFinished(e -> {
            swapContent.run();
            var phase2 = new RotateTransition(TURN_PHASE, flipInner);
            phase2.setAxis(new Point3D(0, 1, 0));
            phase2.setToAngle(0);
            phase2.setInterpolator(EASE);
            phase2.play();
        });

        phase1.play();
    }

    private void animatePageTurnPrev(Runnable swapContent) {
        if (flipInner == null) { swapContent.run(); return; }

        var phase1 = new RotateTransition(TURN_PHASE, flipInner);
        phase1.setAxis(new Point3D(0, 1, 0)); // rotateY
        phase1.setToAngle(90);
        phase1.setInterpolator(EASE);

        phase1.setOnFinished(e -> {
            swapContent.run();
            var phase2 = new RotateTransition(TURN_PHASE, flipInner);
            phase2.setAxis(new Point3D(0, 1, 0));
            phase2.setToAngle(0);
            phase2.setInterpolator(EASE);
            phase2.play();
        });

        phase1.play();
    }

    private boolean allCardsSeen() {
        for (boolean b : seenCard) if (!b) return false;
        return true;
    }

    private void animateLabelXP(Label label, int xp) {
        label.setText("⭐ XP Today: " + xp);
        label.setScaleX(1.16);
        label.setScaleY(1.16);
        label.setStyle("-fx-text-fill: #FFA800; -fx-font-weight: bold;");

        PauseTransition pt = new PauseTransition(Duration.millis(300));
        pt.setOnFinished(e -> {
            label.setScaleX(1);
            label.setScaleY(1);
            label.setStyle("");
        });
        pt.play();
    }

    private void showConfetti() {
        ImageView confetti = new ImageView(new Image(getClass().getResource("/com/example/flashcard/Style/logo/confetti.gif").toExternalForm()));
        confetti.setFitWidth(350);
        confetti.setFitHeight(220);
        celebratePane.getChildren().add(confetti);

        PauseTransition pt = new PauseTransition(Duration.seconds(2));
        pt.setOnFinished(e -> celebratePane.getChildren().remove(confetti));
        pt.play();
    }

    private void reportProgress(int score, String details) {
        JSONObject progress = new JSONObject();
        progress.put("activity_type", "flip_card");
        progress.put("score", score);
        progress.put("details", details);
        HttpRequest req = ApiClient.postJsonAuth("/achievements/progress", progress);
        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString());
    }

    private void reportDeckComplete() {
        JSONObject achievement = new JSONObject();
        achievement.put("type", "deck_complete");
        achievement.put("description", "Completed deck: " + deckName);
        HttpRequest achReq = ApiClient.postJsonAuth("/achievements", achievement);
        ApiClient.http().sendAsync(achReq, HttpResponse.BodyHandlers.ofString());

        JSONObject bonusProgress = new JSONObject();
        bonusProgress.put("activity_type", "deck_complete_bonus");
        bonusProgress.put("score", 20);
        bonusProgress.put("details", "Bonus for completing deck: " + deckName);
        HttpRequest progReq = ApiClient.postJsonAuth("/achievements/progress", bonusProgress);
        ApiClient.http().sendAsync(progReq, HttpResponse.BodyHandlers.ofString());
    }

    private void loadSummary() {
        HttpRequest req = ApiClient.getAuthJson("/achievements/summary");
        ApiClient.http().sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if(resp.statusCode()==200) {
                        JSONObject json = new JSONObject(resp.body());
                        xpToday = json.optInt("xp_today", 0);
                        streak = json.optInt("streak", 0);
                        Platform.runLater(() -> {
                            hudLevel.setText("⭐ XP Today: " + xpToday);
                            hudStreak.setText("🔥 " + streak + "-day streak");
                        });
                    }
                });
    }

    private void setFacesVisibility(boolean frontVisible) {
        if (flipInner == null || flipInner.getChildren().size() < 2) return;
        var frontFace = (StackPane) flipInner.getChildren().get(0);
        var backFace = (StackPane) flipInner.getChildren().get(1);
        frontFace.setVisible(frontVisible);
        frontFace.setManaged(frontVisible);
        backFace.setVisible(!frontVisible);
        backFace.setManaged(!frontVisible);
    }

    private void updateCardPosition() {
        if (cardPositionLabel != null) {
            cardPositionLabel.setText(cards.isEmpty() ? "No cards" : "Card " + (index + 1) + " of " + cards.size());
        }
        if (progressBar != null) progressBar.setProgress(cards.isEmpty() ? 0 : (index + 1.0) / cards.size());
    }

    private void showError(String msg) {
        if (deckTitle != null) deckTitle.setText("Error: " + (msg == null ? "Unknown" : msg));
    }

    private static void safeClear(ImageView iv) {
        if (iv == null) return;
        iv.setImage(null);
        iv.setVisible(false);
    }

    private static void setImage(ImageView iv, String url) {
        if (iv == null) return;
        try { iv.setImage(new Image(url, true)); iv.setVisible(true); }
        catch (Exception ex) { safeClear(iv); }
    }

    private static String ns(String s) { return s == null ? "" : s.trim(); }
}
