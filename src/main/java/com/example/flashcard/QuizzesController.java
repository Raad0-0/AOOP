package com.example.flashcard;

import com.example.flashcard.model.QuizQuestion;
import com.example.flashcard.service.QuizDeckService;
import com.example.flashcard.service.QuizQuestionService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import org.json.JSONArray;
import org.json.JSONObject;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class QuizzesController {
    @FXML private Button backBtn;
    @FXML private Label deckTitle;
    @FXML private Button addBtn;
    @FXML private Button refreshBtn;

    @FXML private TableView<QuizQuestion> questionTable;
    @FXML private TableColumn<QuizQuestion, String> questionCol;
    @FXML private TableColumn<QuizQuestion, String> answerCol;
    @FXML private TableColumn<QuizQuestion, String> updatedCol;
    @FXML private TableColumn<QuizQuestion, QuizQuestion> actionsCol;

    private final ObservableList<QuizQuestion> items = FXCollections.observableArrayList();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private String quizId;
    private String quizTitle;
    private QuizDeckService quizService;
    private QuizQuestionService questionService;
    private com.example.flashcard.rt.RealTimeClient rt;
    private boolean rtConnected = false;

    public void setContext(String quizId, String quizTitle, QuizDeckService quizService, QuizQuestionService questionService) {
        this.quizId = quizId;
        this.quizTitle = quizTitle;
        this.quizService = quizService;
        this.questionService = questionService;
        bindTable();
        ensureRtConnected();
        reload();
    }

    @FXML private void initialize() { }

    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new com.example.flashcard.rt.RealTimeClient();
        rt.connect(com.example.flashcard.ApiClient.baseUrl());
        rt.on("question:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyQuestionEvent(evt));
        });
        rtConnected = true;
    }

    private void applyQuestionEvent(JSONObject evt) {
        String type = evt.optString("type");
        String targetQuiz = evt.optString("quizId", null);
        JSONObject qobj = evt.optJSONObject("question");
        if (targetQuiz == null && qobj != null) targetQuiz = qobj.optString("quizId", null);
        if (targetQuiz == null || !targetQuiz.equals(quizId)) return;

        switch (type) {
            case "created" -> {
                if (qobj == null) return;
//                items.add(0, fromJson(qobj));
            }
            case "updated" -> {
                if (qobj == null) return;
                String id = String.valueOf(qobj.opt("id"));
                for (int i = 0; i < items.size(); i++) {
                    if (id.equals(items.get(i).getId())) {
                        items.set(i, merge(items.get(i), qobj));
                        break;
                    }
                }
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                items.removeIf(x -> id.equals(x.getId()));
            }
        }
    }

    private QuizQuestion fromJson(JSONObject o) {
        QuizQuestion q = new QuizQuestion();
        if (o.has("id")) q.setId(String.valueOf(o.opt("id")));
        if (o.has("question_id")) q.setId(String.valueOf(o.opt("question_id")));
        if (o.has("quizId")) q.setQuizId(String.valueOf(o.opt("quizId")));
        if (o.has("quiz_id")) q.setQuizId(String.valueOf(o.opt("quiz_id")));
        q.setQuestion(o.optString("question", ""));
        q.setQuestionMediaUrl(o.optString("questionMediaUrl", o.optString("question_media_url", null)));
        // MCQ fields
        JSONArray ch = o.optJSONArray("choices");
        if (ch != null) {
            List<String> choices = new ArrayList<>();
            for (int i = 0; i < ch.length(); i++) choices.add(String.valueOf(ch.opt(i)));
            q.setChoices(choices);
        }
        if (o.has("correct_index")) q.setCorrectIndex(o.optInt("correct_index"));
        else if (o.has("correctIndex")) q.setCorrectIndex(o.optInt("correctIndex"));
        // updated time (optional)
        String upd = o.optString("updatedAt", o.optString("updated_at", null));
        if (upd != null && !upd.isBlank()) {
            try { q.setUpdatedAt(java.time.Instant.parse(upd)); } catch (Exception ignore) {}
        }
        return q;
    }

    private QuizQuestion merge(QuizQuestion cur, JSONObject o) {
        if (o.has("question")) cur.setQuestion(o.optString("question", cur.getQuestion()));
        if (o.has("questionMediaUrl") || o.has("question_media_url")) {
            cur.setQuestionMediaUrl(o.optString("questionMediaUrl", o.optString("question_media_url", cur.getQuestionMediaUrl())));
        }
        if (o.has("choices")) {
            JSONArray ch = o.optJSONArray("choices");
            List<String> list = new ArrayList<>();
            if (ch != null) for (int i = 0; i < ch.length(); i++) list.add(String.valueOf(ch.opt(i)));
            cur.setChoices(list);
        }
        if (o.has("correct_index") || o.has("correctIndex")) {
            cur.setCorrectIndex(o.has("correct_index") ? o.optInt("correct_index") : o.optInt("correctIndex"));
        }
        return cur;
    }

    private void bindTable() {
        deckTitle.setText("Quiz: " + (quizTitle == null ? "" : quizTitle));
        questionTable.setItems(items);
        questionTable.setPlaceholder(new Label("No questions."));

        questionCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getQuestion())));
        // Show either MCQ summary or short-answer
        updatedCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().getUpdatedAt() == null ? "-" : dtf.format(c.getValue().getUpdatedAt())));

        actionsCol.setCellValueFactory(param -> new ReadOnlyObjectWrapper<>(param.getValue()));
        actionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn = new Button("Edit");
            private final Button delBtn = new Button("Delete");
            private final HBox box = new HBox(8, editBtn, delBtn);
            {

                editBtn.getStyleClass().addAll("action-btn","action-edit");
                delBtn.getStyleClass().addAll("action-btn","action-del");
                box.getStyleClass().add("actions-box");

                editBtn.setOnAction(e -> onEdit(getTableView().getItems().get(getIndex())));
                delBtn.setOnAction(e -> onDelete(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(QuizQuestion q, boolean empty) {
                super.updateItem(q, empty);
                setGraphic(empty || q == null ? null : box);
            }
        });

        backBtn.setOnAction(e -> {
            if (rt != null) rt.close();
            rtConnected = false;
            SceneNavigator.back();
        });

        addBtn.setOnAction(e -> onAdd());
        refreshBtn.setOnAction(e -> reload());
    }

    private void reload() {
        try {
            var list = questionService.listByQuizStr(quizId);
            items.setAll(list);
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Failed to load questions", ex.getMessage());
        }
    }

    private void onAdd() {
        QuizQuestion created = openForm(null);
        if (created == null) return;
        // Pull fresh list (server may set ids/timestamps/choices normalization)
        reload();
    }

    private void onEdit(QuizQuestion row) {
        if (row == null) return;
        QuizQuestion saved = openForm(row);
        if (saved == null) return;
        reload();
    }

    private void onDelete(QuizQuestion row) {
        if (row == null) return;
        var a = new Alert(Alert.AlertType.CONFIRMATION, "Delete this question?", ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText("Confirm delete");
        var res = a.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;
        try {
            questionService.deleteStr(row.getId());
            items.remove(row);
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Delete failed", ex.getMessage());
        }
    }

    private QuizQuestion openForm(QuizQuestion existing) {
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/quiz-form.fxml"));
            DialogPane pane = loader.load();
            var controller = (QuizzesFormController) loader.getController();
            controller.setServices(questionService);
            controller.setContext(quizId, existing);

            Dialog<QuizQuestion> dialog = new Dialog<>();
            dialog.setTitle(existing == null ? "Add Question" : "Edit Question");
            dialog.setDialogPane(pane);
            dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
            ok.disableProperty().bind(controller.validProperty().not());
            dialog.setResultConverter(bt -> bt == ButtonType.OK ? controller.submitAndReturn() : null);
            return dialog.showAndWait().orElse(null);
        } catch (Exception ex) {
            showError("Open form failed", ex.getMessage());
            return null;
        }
    }

    private void showAuthError(String msg) {
        var a = new Alert(Alert.AlertType.WARNING, "Session expired. Please log in again.\n" + (msg == null ? "" : msg), ButtonType.OK);
        a.setHeaderText("Authentication required");
        a.showAndWait();
        Session.getInstance().setToken(null);
        SceneNavigator.back();
    }
    private void showError(String title, String msg) {
        var a = new Alert(Alert.AlertType.ERROR, msg == null ? "Unknown error" : msg, ButtonType.OK);
        a.setHeaderText(title);
        a.showAndWait();
    }
    private String ns(String s) { return s == null ? "" : s.trim(); }
}
