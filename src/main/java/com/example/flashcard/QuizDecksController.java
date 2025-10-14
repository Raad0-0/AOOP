package com.example.flashcard;

import com.example.flashcard.model.QuizDeck;
import com.example.flashcard.model.dto.QuizDeckCreate;
import com.example.flashcard.model.dto.QuizDeckUpdate;
import com.example.flashcard.service.QuizDeckService;
import com.example.flashcard.service.QuizQuestionService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.HBox;
import org.json.JSONObject;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class QuizDecksController {
    @FXML private Button backBtn;
    @FXML private TextField searchField;
    @FXML private Button addBtn;
    @FXML private Button refreshBtn;

    @FXML private TableView<QuizDeck> quizTable;
    @FXML private TableColumn<QuizDeck, String> titleCol;
    @FXML private TableColumn<QuizDeck, String> countCol;
    @FXML private TableColumn<QuizDeck, String> updatedCol;
    @FXML private TableColumn<QuizDeck, QuizDeck> actionsCol;

    private final ObservableList<QuizDeck> allItems = FXCollections.observableArrayList();
    private final ObservableList<QuizDeck> viewItems = FXCollections.observableArrayList();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private QuizDeckService quizService;
    private QuizQuestionService questionService;
    private com.example.flashcard.rt.RealTimeClient rt;
    private boolean rtConnected = false;

    public void setServices(QuizDeckService quizService, QuizQuestionService questionService, UUID userId) {
        this.quizService = quizService;
        this.questionService = questionService;
        bindTable();
        ensureRtConnected(); // NEW
        reload();
    }

    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new com.example.flashcard.rt.RealTimeClient();
        rt.connect(com.example.flashcard.ApiClient.baseUrl());
        rt.on("quiz:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyQuizEvent(evt));
        });
        rt.on("question:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyQuestionEvent(evt));
        });
        rtConnected = true;
    }

    private void applyQuestionEvent(JSONObject evt) {
        String type = evt.optString("type");
        // event payload from server: { type, question: { quizId, ... } } for created/updated
        // or { type, id, quizId } for deleted
        String quizId = null;
        JSONObject q = evt.optJSONObject("question");
        if (q != null) quizId = String.valueOf(q.opt("quizId"));
        if (quizId == null) quizId = String.valueOf(evt.opt("quizId"));
        if (quizId == null || quizId.isEmpty()) return;

        for (int i = 0; i < allItems.size(); i++) {
            if (quizId.equals(allItems.get(i).getId())) {
                var deck = allItems.get(i);
                int count = deck.getQuestionCount();
                switch (type) {
                    case "created" -> deck.setQuestionCount(count + 1);
                    case "deleted" -> deck.setQuestionCount(Math.max(0, count - 1));
                    case "updated" -> { /* no change to count */ }
                }
                allItems.set(i, deck);
                break;
            }
        }
        applySearch(searchField == null ? "" : searchField.getText());
    }



    private void applyQuizEvent(JSONObject evt) {
        String type = evt.optString("type");
        switch (type) {
            case "created" -> {
                JSONObject j = evt.optJSONObject("quiz");
                if (j == null) return;
                var q = new com.example.flashcard.model.QuizDeck();
                q.setId(String.valueOf(j.opt("id")));
                q.setTitle(j.optString("title", ""));
                q.setDescription(j.optString("description", ""));
                q.setQuestionCount(j.optInt("questionCount", 0));
                allItems.add(0, q);
                applySearch(searchField == null ? "" : searchField.getText());
            }
            case "updated" -> {
                JSONObject j = evt.optJSONObject("quiz");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                for (int i = 0; i < allItems.size(); i++) {
                    if (id.equals(allItems.get(i).getId())) {
                        var q = allItems.get(i);
                        q.setTitle(j.optString("title", q.getTitle()));
                        q.setDescription(j.optString("description", q.getDescription()));
                        q.setQuestionCount(j.optInt("questionCount", q.getQuestionCount()));
                        allItems.set(i, q);
                        break;
                    }
                }
                applySearch(searchField == null ? "" : searchField.getText());
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                allItems.removeIf(q -> id.equals(q.getId()));
                applySearch(searchField == null ? "" : searchField.getText());
            }
        }
    }



    @FXML private void initialize() { }

    private void bindTable() {
        quizTable.setItems(viewItems);
        quizTable.setEditable(true);
        quizTable.setPlaceholder(new Label("No quizzes yet."));

        titleCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getTitle())));
        titleCol.setCellFactory(TextFieldTableCell.forTableColumn());
        titleCol.setOnEditCommit(evt -> onInlineRename(evt.getRowValue(), evt.getNewValue()));

        countCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(String.valueOf(c.getValue().getQuestionCount())));
        updatedCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().getUpdatedAt() == null ? "-" : dtf.format(c.getValue().getUpdatedAt())
        ));

        actionsCol.setCellValueFactory(param -> new ReadOnlyObjectWrapper<>(param.getValue()));
        actionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button openBtn = new Button("Questions");
            private final Button editBtn = new Button("Edit");
            private final Button delBtn  = new Button("Delete");
            private final HBox box = new HBox(openBtn, editBtn, delBtn);

            {
                openBtn.getStyleClass().addAll("action-btn","action-open");
                editBtn.getStyleClass().addAll("action-btn","action-edit");
                delBtn.getStyleClass().addAll("action-btn","action-del");
                box.getStyleClass().add("actions-box");

                openBtn.setOnAction(e -> onOpen(getCurrent()));
                editBtn.setOnAction(e -> onEdit(getCurrent()));
                delBtn.setOnAction(e -> onDelete(getCurrent()));
            }

            private QuizDeck getCurrent() {
                int i = getIndex();
                return i >= 0 && i < getTableView().getItems().size()
                        ? getTableView().getItems().get(i) : null;
            }

            @Override protected void updateItem(QuizDeck deck, boolean empty) {
                super.updateItem(deck, empty);
                setGraphic(empty || deck == null ? null : box);
            }
        });




        if (backBtn != null) backBtn.setOnAction(e -> {
            if (rt != null) rt.close();
            rtConnected = false;
            SceneNavigator.back();
        });
        addBtn.setOnAction(e -> onAdd());
        refreshBtn.setOnAction(e -> reload());
        if (searchField != null) {
            searchField.textProperty().addListener((obs, ov, nv) -> applySearch(nv));
        }
    }

    private void reload() {
        try {
            var list = quizService.listMine();
            allItems.setAll(list);
            applySearch(searchField == null ? "" : searchField.getText());
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Failed to load quizzes", ex.getMessage());
        }
    }

    private void onAdd() {
        QuizDeck created = openForm(null);
        if (created == null) return;
//        allItems.add(0, created);
//        applySearch(searchField == null ? "" : searchField.getText());
    }

    private void onEdit(QuizDeck row) {
        if (row == null) return;
        QuizDeck saved = openForm(row);
        if (saved == null) return;
        int idx = allItems.indexOf(row);
        if (idx >= 0) allItems.set(idx, saved);
        applySearch(searchField == null ? "" : searchField.getText());
    }

    private void onDelete(QuizDeck row) {
        if (row == null) return;
        var a = new Alert(Alert.AlertType.CONFIRMATION, "Delete quiz \"" + ns(row.getTitle()) + "\"?", ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText("Confirm delete");
        var res = a.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;
        try {
            if (quizService instanceof com.example.flashcard.service.http.HttpQuizDeckService h) {
                h.setCurrentQuizIdStr(row.getId());
            }
            quizService.delete(null);
            allItems.remove(row);
            applySearch(searchField == null ? "" : searchField.getText());
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Delete quiz failed", ex.getMessage());
        }
    }

    private void onOpen(QuizDeck row) {
        if (row == null) return;
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/quizzes.fxml"));
            Parent root = loader.load();
            var controller = (QuizzesController) loader.getController();
            controller.setContext(row.getId(), ns(row.getTitle()), quizService, questionService);
            SceneNavigator.switchScene(quizTable, root, "Questions: " + ns(row.getTitle()));
        } catch (Exception ex) {
            showError("Open questions failed", ex.getMessage());
        }
    }

    private void onInlineRename(QuizDeck row, String newTitle) {
        if (row == null) return;
        try {
            if (quizService instanceof com.example.flashcard.service.http.HttpQuizDeckService h) {
                h.setCurrentQuizIdStr(row.getId());
            }
            QuizDeckUpdate dto = new QuizDeckUpdate(ns(newTitle), row.getDescription());
            QuizDeck saved = quizService.update(null, dto);
            int idx = allItems.indexOf(row);
            if (idx >= 0) allItems.set(idx, saved);
            applySearch(searchField == null ? "" : searchField.getText());
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Rename failed", ex.getMessage());
            reload();
        }
    }

    private QuizDeck openForm(QuizDeck existing) {
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/quiz-deck-form.fxml"));
            DialogPane pane = loader.load();
            var controller = (QuizDeckFormController) loader.getController();
            controller.setService(quizService);
            controller.setExisting(existing);

            Dialog<QuizDeck> dialog = new Dialog<>();
            dialog.setTitle(existing == null ? "Add Quiz" : "Edit Quiz");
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

    private void applySearch(String q) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        viewItems.setAll(allItems.filtered(d -> {
            if (needle.isEmpty()) return true;
            String name = ns(d.getTitle()).toLowerCase();
            return name.contains(needle);
        }));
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
