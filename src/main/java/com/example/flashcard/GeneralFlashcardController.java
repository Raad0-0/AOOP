package com.example.flashcard;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.service.FlashcardService;
import com.example.flashcard.service.http.HttpFlashcardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Point3D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class GeneralFlashcardController {

    @FXML private Label deckTitle;
    @FXML private Label cardPositionLabel;

    @FXML private ImageView frontImage;
    @FXML private Label     frontText;
    @FXML private ImageView backImage;
    @FXML private Label     backText;

    @FXML private Button prevBtn;
    @FXML private Button flipBtn;
    @FXML private Button nextBtn;
    @FXML private Button exitButton;

    @FXML private Button dashboardNav;
    @FXML private Button flashcardNav;
    @FXML private Button quizzesNav;
    @FXML private Button messagingNav;
    @FXML private ProgressBar progressBar;

    @FXML private StackPane flipInner;
    @FXML private StackPane backCounter;

    private String deckId;
    private String deckName;

    private final List<Flashcard> cards = new ArrayList<>();
    private int index = 0;
    private boolean showingFront = true;

    private FlashcardService flashcardService;

    private static final String DEFAULT_Q_IMAGE =
            GeneralFlashcardController.class.getResource("/com/example/flashcard/Style/logo/question.jpg").toExternalForm();
    private static final String DEFAULT_A_IMAGE =
            GeneralFlashcardController.class.getResource("/com/example/flashcard/Style/logo/Answer (2).png").toExternalForm();
    private static final String DEFAULT_Q_TEXT = "Question";
    private static final String DEFAULT_A_TEXT = "Answer";

    // Shared timings/easing
    private static final Duration TURN_PHASE = Duration.millis(160);
    private static final Duration FLIP_PHASE = Duration.millis(160);
    private static final Interpolator EASE = Interpolator.SPLINE(0.2, 0.7, 0.1, 1);

    @FXML
    private void initialize() {
        if (dashboardNav != null)
            dashboardNav.setOnAction(e -> {
                var s = Session.getInstance();
                if (s.getRole() == null || s.getRole().isBlank()) s.applyRoleFromTokenIfMissing();
                boolean isGuardian = s.isRole("Guardian");
                var src = (javafx.scene.Node) e.getSource();
                if (isGuardian) SceneNavigator.switchScene(src, SceneNavigator.GUARDIAN_DASHBOARD, "Dashboard");
                else SceneNavigator.switchScene(src, SceneNavigator.GENERAL_DASHBOARD, "Dashboard");
            });

        if (flashcardNav != null)
            flashcardNav.setOnAction(e -> SceneNavigator.switchScene((javafx.scene.Node)e.getSource(),
                    SceneNavigator.FLASHDECK, "Flashcards"));
        if (quizzesNav != null)
            quizzesNav.setOnAction(e -> SceneNavigator.switchScene((javafx.scene.Node)e.getSource(),
                    SceneNavigator.QUIZZES, "Quizzes"));
        if (messagingNav != null)
            messagingNav.setOnAction(e -> SceneNavigator.switchScene((javafx.scene.Node)e.getSource(),
                    SceneNavigator.MESSAGING, "Messaging"));

        if (flashcardService == null) {
            HttpClient http = ApiClient.http();
            ObjectMapper om = new ObjectMapper();
            String base = ApiClient.baseUrl();
            Supplier<String> token = ApiClient::token;
            flashcardService = new HttpFlashcardService(http, om, base, token);
        }

        if (flipBtn != null) flipBtn.setOnAction(e -> onFlip());
        if (nextBtn != null) nextBtn.setOnAction(e -> next());
        if (prevBtn != null) prevBtn.setOnAction(e -> prev());
        if (exitButton != null) exitButton.setOnAction(e -> SceneNavigator.back());

        // Default to front visible
        if (flipInner != null && !flipInner.getStyleClass().contains("front-state")) {
            flipInner.getStyleClass().add("front-state");
            setFacesVisibility(true);
        }

        // If you previously applied setRotate(180) to backCounter, remove it.
        // Not needed for the half-flip approach; we keep text upright by swapping at 90°.
    }

    public void setContext(String id, String name) {
        this.deckId = id;
        this.deckName = name == null ? "" : name;
        if (deckTitle != null) deckTitle.setText(this.deckName.isBlank() ? "Flashcards" : ("Flashcards: " + this.deckName));
        loadAsync();
    }
    public void setDeckContext(int deckId, String name) { setContext(String.valueOf(deckId), name); }

    private void loadAsync() {
        CompletableFuture
                .supplyAsync(() -> {
                    try {
                        if (flashcardService instanceof HttpFlashcardService h) {
                            return h.listByDeckPublicStr(deckId); // public read
                        }
                        return flashcardService.listByDeckStr(deckId);
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .whenComplete((list, err) -> Platform.runLater(() -> {
                    if (err != null) {
                        Throwable cause = err.getCause() != null ? err.getCause() : err;
                        String msg = cause.getMessage();
                        if (cause instanceof SecurityException && msg != null && msg.toLowerCase().contains("missing auth")) {
                            SceneNavigator.switchScene(flipInner, SceneNavigator.LOGIN, "Login");
                            return;
                        }
                        showError("Failed to load: " + (msg == null ? "Unknown error" : msg));
                        cards.clear();
                        index = 0;
                        render();
                        return;
                    }
                    cards.clear();
                    cards.addAll(list == null ? List.of() : list);
                    index = 0;
                    showingFront = true;
                    updateCardPosition();
                    render();
                }));
    }

    private void render() {
        showingFront = true;
        if (flipInner != null) {
            flipInner.getStyleClass().removeAll("front-state","back-state");
            flipInner.getStyleClass().add("front-state");
            setFacesVisibility(true);
        }

        if (cards.isEmpty()) {
            safeClear(frontImage); safeClear(backImage);
            if (frontText != null) { frontText.setText(""); frontText.setVisible(true); }
            if (backText  != null) { backText.setText("");  backText.setVisible(true); }
            updateCardPosition();
            setFacesVisibility(true);
            return;
        }

        Flashcard c = cards.get(index);

        String frontT = ns(c.getTerm());
        String backT  = ns(c.getDefinition());
        if (frontText != null) { frontText.setText(frontT.isBlank() ? DEFAULT_Q_TEXT : frontT); frontText.setVisible(true); }
        if (backText  != null) { backText.setText(backT.isBlank()  ? DEFAULT_A_TEXT : backT);  backText.setVisible(true); }

        String qUrl = ns(c.getQuestionMediaUrl());
        String aUrl = ns(c.getAnswerMediaUrl());
        setImage(frontImage, qUrl.isBlank() ? DEFAULT_Q_IMAGE : qUrl);
        setImage(backImage,  aUrl.isBlank() ? DEFAULT_A_IMAGE : aUrl);

        setFacesVisibility(showingFront);

        if (prevBtn != null) prevBtn.setDisable(index <= 0);
        if (nextBtn != null) nextBtn.setDisable(index >= cards.size() - 1);
        updateCardPosition();
    }

    /* Half‑flip for the Flip button: 0 -> 90 (swap) -> 0. No mirrored text. */
    private void onFlip() {
        if (cards.isEmpty() || flipInner == null) return;

        var toEdge = new RotateTransition(FLIP_PHASE, flipInner);
        toEdge.setAxis(new Point3D(1,0,0)); // rotateX
        toEdge.setToAngle(90);
        toEdge.setInterpolator(EASE);

        toEdge.setOnFinished(ev -> {
            showingFront = !showingFront;
            setFacesVisibility(showingFront);

            var backToFlat = new RotateTransition(FLIP_PHASE, flipInner);
            backToFlat.setAxis(new Point3D(1,0,0)); // rotateX
            backToFlat.setToAngle(0);
            backToFlat.setInterpolator(EASE);
            backToFlat.play();
        });

        toEdge.play();
    }

    /* Next/Prev with page‑turn left/right (rotateY). Card returns to 0°, so no mirroring at rest. */
    private void next() {
        if (index < cards.size() - 1) {
            animatePageTurnNext(() -> {
                index++;
                showingFront = true;
                render();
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

    /* Utilities */

    private void setFacesVisibility(boolean frontVisible) {
        if (flipInner == null || flipInner.getChildren().size() < 2) return;
        var frontFace = (StackPane) flipInner.getChildren().get(0);
        var backFace  = (StackPane) flipInner.getChildren().get(1);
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

    private static String ns(String s) { return s == null ? "" : s.trim(); }

    private static void setImage(ImageView iv, String url) {
        if (iv == null) return;
        try { iv.setImage(new Image(url, true)); iv.setVisible(true); }
        catch (Exception ex) { safeClear(iv); }
    }
    private static void safeClear(ImageView iv) {
        if (iv == null) return;
        iv.setImage(null);
        iv.setVisible(false);
    }
}
