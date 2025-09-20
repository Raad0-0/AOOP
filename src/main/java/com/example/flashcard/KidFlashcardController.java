package com.example.flashcard;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class KidFlashcardController {

    // UI refs
    @FXML private ImageView cardImage;
    @FXML private Label answerLabel;
    @FXML private Label learnedCount;
    @FXML private Label progressText;
    @FXML private ProgressBar progressBar;

    @FXML private Button prevBtn;
    @FXML private Button nextBtn;
    @FXML private Button revealBtn;
    @FXML private Button shuffleBtn;
    @FXML private Button markBtn;

    // Model
    public static class Card {
        public final Image image;
        public final String answer;
        public boolean learned;

        public Card(Image image, String answer) {
            this.image = image;
            this.answer = answer;
            this.learned = false;
        }
    }

    private final List<Card> cards = new ArrayList<>();
    private int index = 0;

    // Call this from your Application or after FXMLLoader loads, to inject data
    public void setCards(List<Card> data) {
        cards.clear();
        cards.addAll(data);
        index = 0;
        updateView();
        updateProgress();
    }

    // Convenience loader using resource paths (optional)
    public void setCardsFromResources(List<String> imageResourcePaths, List<String> answers) {
        cards.clear();
        for (int i = 0; i < imageResourcePaths.size(); i++) {
            String path = imageResourcePaths.get(i);
            String ans = i < answers.size() ? answers.get(i) : "";
            Image img = new Image(getClass().getResourceAsStream(path), 520, 320, true, true);
            cards.add(new Card(img, ans));
        }
        index = 0;
        updateView();
        updateProgress();
    }

    @FXML
    private void initialize() {
        // Hide answer on start
        setAnswerVisible(false);

        // Disable nav when empty
        updateNavDisabled();
    }

    // UI Actions

    @FXML
    private void onPrev() {
        if (cards.isEmpty()) return;
        index = (index - 1 + cards.size()) % cards.size();
        setAnswerVisible(false);
        updateView();
    }

    @FXML
    private void onNext() {
        if (cards.isEmpty()) return;
        index = (index + 1) % cards.size();
        setAnswerVisible(false);
        updateView();
    }

    @FXML
    private void onReveal() {
        setAnswerVisible(!answerLabel.isVisible());
    }

    @FXML
    private void onShuffle() {
        if (cards.isEmpty()) return;
        Collections.shuffle(cards);
        index = 0;
        setAnswerVisible(false);
        updateView();
    }

    @FXML
    private void onMarkLearned() {
        if (cards.isEmpty()) return;
        Card c = cards.get(index);
        c.learned = true;
        updateProgress();
        // Optional: auto-advance
        onNext();
    }

    // Optional avatar/menu click from top bar ImageView
    @FXML
    private void onAvatarClick() {
        // TODO: open profile menu or settings
        System.out.println("Avatar clicked");
    }

    // Helpers

    private void updateView() {
        if (cards.isEmpty()) {
            cardImage.setImage(null);
            answerLabel.setText("");
            updateNavDisabled();
            return;
        }
        Card c = cards.get(index);
        cardImage.setImage(c.image);
        answerLabel.setText(c.answer != null ? c.answer : "");
        updateNavDisabled();
    }

    private void updateNavDisabled() {
        boolean empty = cards.isEmpty();
        prevBtn.setDisable(empty);
        nextBtn.setDisable(empty);
        revealBtn.setDisable(empty);
        shuffleBtn.setDisable(empty);
        markBtn.setDisable(empty);
    }

    private void updateProgress() {
        int learned = 0;
        for (Card c : cards) if (c.learned) learned++;
        int total = Math.max(cards.size(), 1);
        double p = (double) learned / total;

        learnedCount.setText(String.valueOf(learned));
        progressBar.setProgress(p);
        progressText.setText(Math.round(p * 100) + "% Complete");
    }

    private void setAnswerVisible(boolean show) {
        answerLabel.setVisible(show);
        answerLabel.setManaged(show);
    }
}
