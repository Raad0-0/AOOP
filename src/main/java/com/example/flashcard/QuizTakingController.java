package com.example.flashcard;

import com.example.flashcard.model.QuizQuestion;
import com.example.flashcard.service.QuizQuestionService;
import com.example.flashcard.service.http.HttpQuizQuestionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class QuizTakingController {

    @FXML private Label quizTitleLabel;
    @FXML private Label timerLabel;
    @FXML private Label questionCounterLabel;
    @FXML private ProgressBar progressBar;
    @FXML private Label questionLabel;
    @FXML private VBox optionsBox;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Button submitButton;

    private QuizQuestionService questionService;
    private String quizId;
    private String quizTitle;

    private static final class VM {
        final String prompt;
        final String mediaUrl;                 // NEW
        final List<String> choices;
        final Integer correctIndex;
        final List<Integer> shuffled;
        Integer selectedOriginalIndex;

        VM(String p, String m, List<String> ch, Integer ci, List<Integer> sh) {
            this.prompt = p; this.mediaUrl = m; this.choices = ch; this.correctIndex = ci; this.shuffled = sh;
        }
        boolean isMcq() {
            return choices != null && correctIndex != null &&
                    choices.size() >= 2 && choices.size() <= 8 &&
                    correctIndex >= 0 && correctIndex < choices.size();
        }
        boolean isCorrect() {
            return isMcq() && Objects.equals(selectedOriginalIndex, correctIndex);
        }
    }

    private final List<VM> items = new ArrayList<>();
    private int cur = 0;

    private java.util.concurrent.ScheduledExecutorService scheduler;
    private long remainingSeconds = Duration.ofMinutes(10).getSeconds();

    @FXML
    private void initialize() {
        HttpClient http = ApiClient.http();
        ObjectMapper om = new ObjectMapper();
        String base = ApiClient.baseUrl();
        Supplier<String> token = ApiClient::token;
        questionService = new HttpQuizQuestionService(http, om, base, token);

        updateTimerLabel();
    }

    public void setContext(String quizId, String quizTitle) {
        this.quizId = quizId;
        this.quizTitle = quizTitle == null ? "Quiz" : quizTitle;
        quizTitleLabel.setText(this.quizTitle);
        startTimer();
        loadAsync();
    }

    private void startTimer() {
        stopTimer();
        scheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            remainingSeconds = Math.max(0, remainingSeconds - 1);
            Platform.runLater(this::updateTimerLabel);
            if (remainingSeconds == 0) stopTimer();
        }, 1, 1, java.util.concurrent.TimeUnit.SECONDS);
    }

    private void stopTimer() {
        if (scheduler != null) { scheduler.shutdownNow(); scheduler = null; }
    }

    private void updateTimerLabel() {
        long m = remainingSeconds / 60, s = remainingSeconds % 60;
        timerLabel.setText(String.format("%02d:%02d", m, s));
    }

    private void loadAsync() {
        CompletableFuture
                .supplyAsync(() -> {
                    try {
                        return ((com.example.flashcard.service.http.HttpQuizQuestionService) questionService)
                                .listByQuizForView(quizId);
                    } catch (Exception ex) { throw new RuntimeException(ex); }
                })
                .whenComplete((list, err) -> Platform.runLater(() -> {
                    if (err != null) {
                        showError("Failed to load quiz: " + err.getMessage());
                        return;
                    }
                    build(list == null ? List.of() : list);
                    show(0);
                }));
    }

    private void showError(String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR, msg == null ? "Unknown error" : msg, ButtonType.OK);
        a.setHeaderText("Error");
        a.showAndWait();
    }

    private void build(List<QuizQuestion> qs) {
        items.clear();
        Random rnd = new Random();
        for (QuizQuestion q : qs) {
            List<String> ch = q.getChoices() == null ? List.of() : q.getChoices();  // guard null
            Integer ci = q.getCorrectIndex();
            List<Integer> sh = null;
            if (!ch.isEmpty() && ci != null && ci >= 0 && ci < ch.size()) {
                sh = new ArrayList<>();
                for (int i = 0; i < ch.size(); i++) sh.add(i);
                Collections.shuffle(sh, rnd);
            }
            items.add(new VM(q.getQuestion(), q.getQuestionMediaUrl(), ch, ci, sh));
        }
    }

    private void show(int idx) {
        if (items.isEmpty()) {
            questionLabel.setText("No questions.");
            optionsBox.getChildren().clear();
            optionsBox.getStyleClass().add("options-wrap");
            questionCounterLabel.setText("Question 0 of 0");
            progressBar.setProgress(0);
            return;
        }
        cur = Math.max(0, Math.min(idx, items.size() - 1));
        VM vm = items.get(cur);

        questionLabel.setText(vm.prompt == null ? "" : vm.prompt);
        questionCounterLabel.setText("Question " + (cur + 1) + " of " + items.size());
        progressBar.setProgress(items.size() == 1 ? 1.0 : (double) cur / (items.size() - 1));

        renderLinkIfAny(vm);       // NEW
        renderOptions(vm);
        previousButton.setDisable(cur == 0);
        nextButton.setDisable(cur >= items.size() - 1);
    }

    private void renderLinkIfAny(VM vm) {
        // Insert a hyperlink to open the question media URL (if present) as the first child
        if (vm.mediaUrl != null && !vm.mediaUrl.isBlank()) {
            Hyperlink link = new Hyperlink("Open question media");
            link.getStyleClass().add("muted");
            link.setOnAction(e -> {
                try {
                    if (java.awt.Desktop.isDesktopSupported()) {
                        java.awt.Desktop.getDesktop().browse(URI.create(vm.mediaUrl));
                    } else {
                        showError("Opening links is not supported on this platform.");
                    }
                } catch (Exception ex) {
                    showError("Could not open link: " + ex.getMessage());
                }
            });
            // Ensure link is at top; remove any prior link from previous render
            if (!optionsBox.getChildren().isEmpty() && optionsBox.getChildren().get(0) instanceof Hyperlink) {
                optionsBox.getChildren().remove(0);
            }
            optionsBox.getChildren().add(0, link);
        } else {
            // Remove stale link if previous question had one
            if (!optionsBox.getChildren().isEmpty() && optionsBox.getChildren().get(0) instanceof Hyperlink) {
                optionsBox.getChildren().remove(0);
            }
        }
    }

    private void renderOptions(VM vm) {
        boolean firstIsLink = !optionsBox.getChildren().isEmpty() && optionsBox.getChildren().get(0) instanceof Hyperlink;
        optionsBox.getChildren().subList(firstIsLink ? 1 : 0, optionsBox.getChildren().size()).clear();

        if (!vm.isMcq()) {
            Label l = new Label("Invalid MCQ configuration.");
            l.getStyleClass().add("muted");
            optionsBox.getChildren().add(l);
            return;
        }

        ToggleGroup group = new ToggleGroup();
        group.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            // remove selected style
            if (oldT instanceof RadioButton rbOld) rbOld.getStyleClass().remove("opt-selected");
            // add selected style
            if (newT instanceof RadioButton rbNew) {
                if (!rbNew.getStyleClass().contains("opt-selected")) rbNew.getStyleClass().add("opt-selected");
            }
        });

        for (int pos = 0; pos < vm.shuffled.size(); pos++) {
            int originalIdx = vm.shuffled.get(pos);
            String label = vm.choices.get(originalIdx);

            RadioButton rb = new RadioButton(label);
            rb.getStyleClass().addAll("option", "opt-card"); // base classes
            rb.setToggleGroup(group);
            rb.setUserData(originalIdx);

            if (Objects.equals(vm.selectedOriginalIndex, originalIdx)) {
                rb.setSelected(true);
                if (!rb.getStyleClass().contains("opt-selected")) rb.getStyleClass().add("opt-selected");
            }

            rb.setOnAction(e -> vm.selectedOriginalIndex = (Integer) rb.getUserData());
            optionsBox.getChildren().add(rb);
        }
    }


    @FXML private void onPrevious() { if (cur > 0) show(cur - 1); }
    @FXML private void onNext() { if (cur < items.size() - 1) show(cur + 1); }
    @FXML private void onExit() {
        stopTimer();
        SceneNavigator.switchScene(timerLabel, SceneNavigator.QUIZZES, "Quizzes");
    }

    @FXML private void onSubmit() {
        int answered = 0, correct = 0;
        for (VM vm : items) {
            if (vm.isMcq() && vm.selectedOriginalIndex != null) {
                answered++;
                if (vm.isCorrect()) correct++;
            }
        }
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Quiz submitted");
        a.setHeaderText("Score");
        a.setContentText("Answered " + answered + " / " + items.size() + ", Correct " + correct);
        a.showAndWait();
        stopTimer();
        SceneNavigator.back();
    }
}
