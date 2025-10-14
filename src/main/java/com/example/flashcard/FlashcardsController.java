package com.example.flashcard;

import com.example.flashcard.model.Flashcard;
import com.example.flashcard.model.dto.FlashcardCreate;
import com.example.flashcard.model.dto.FlashcardUpdate;
import com.example.flashcard.rt.RealTimeClient;
import com.example.flashcard.service.DeckService;
import com.example.flashcard.service.FlashcardService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.util.Callback;
import org.json.JSONObject;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class FlashcardsController {

    @FXML private Button backBtn;
    @FXML private Label deckTitle;
    @FXML private Button addBtn;
    @FXML private Button refreshBtn;

    @FXML private TableView<Flashcard> cardTable;
    @FXML private TableColumn<Flashcard, String> termCol;
    @FXML private TableColumn<Flashcard, String> defCol;
    @FXML private TableColumn<Flashcard, String> updatedCol;
    @FXML private TableColumn<Flashcard, Flashcard> actionsCol;

    private final ObservableList<Flashcard> items = FXCollections.observableArrayList();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private String deckId;
    private String deckName;
    private DeckService deckService;
    private FlashcardService flashcardService;
    private RealTimeClient rt;   // RT socket
    private boolean rtConnected = false;

    public void setContext(String deckId, String deckName, DeckService deckService, FlashcardService flashcardService) {
        this.deckId = deckId;
        this.deckName = deckName;
        this.deckService = deckService;
        this.flashcardService = flashcardService;
        bindTable();
        ensureRtConnected();
        reload();
    }

    public void setContext(String deckId, String deckName, DeckService deckService) {
        setContext(deckId, deckName, deckService, null);
    }

    @FXML private void initialize() { }

    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new com.example.flashcard.rt.RealTimeClient();
        rt.connect(com.example.flashcard.ApiClient.baseUrl());
        rt.on("flashcard:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyFlashcardEvent(evt));
        });
        rtConnected = true;
    }

    private void applyFlashcardEvent(JSONObject evt) {
        String type = evt.optString("type");
        String targetDeck = evt.optString("deckId", null);
        if (targetDeck == null && evt.has("card")) {
            JSONObject c = evt.optJSONObject("card");
            if (c != null) targetDeck = c.optString("deckId", null);
        }
        if (targetDeck == null || !targetDeck.equals(deckId)) return;

        switch (type) {
            case "created" -> {
                JSONObject j = evt.optJSONObject("card");
                if (j == null) return;
                Flashcard c = fromJsonCard(j);
//                items.add(0, c);
            }
            case "updated" -> {
                JSONObject j = evt.optJSONObject("card");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                for (int i = 0; i < items.size(); i++) {
                    if (id.equals(items.get(i).getId())) {
                        items.set(i, merge(items.get(i), j));
                        break;
                    }
                }
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                items.removeIf(c -> id.equals(c.getId()));
            }
        }
    }

    private Flashcard fromJsonCard(JSONObject j) {
        Flashcard c = new Flashcard();
        c.setId(String.valueOf(j.opt("id")));
        c.setDeckId(String.valueOf(j.opt("deckId")));
        // Prefer canonical names; fall back to term/definition if server uses those
        c.setTerm(j.optString("question", j.optString("term", "")));
        c.setDefinition(j.optString("answer", j.optString("definition", "")));
        c.setQuestionMediaUrl(optTrim(j, "questionMediaUrl"));
        c.setAnswerMediaUrl(optTrim(j, "answerMediaUrl"));
        String updated = j.optString("updatedAt", null);
        if (updated != null && !updated.isBlank()) {
            try { c.setUpdatedAt(java.time.Instant.parse(updated)); } catch (Exception ignored) {}
        }
        return c;
    }

    private Flashcard merge(Flashcard existing, JSONObject j) {
        String term = j.optString("question", j.optString("term", existing.getTerm()));
        String def  = j.optString("answer",   j.optString("definition", existing.getDefinition()));
        existing.setTerm(term);
        existing.setDefinition(def);
        String qmu = optTrim(j, "questionMediaUrl");
        String amu = optTrim(j, "answerMediaUrl");
        if (qmu != null || j.has("questionMediaUrl")) existing.setQuestionMediaUrl(qmu);
        if (amu != null || j.has("answerMediaUrl")) existing.setAnswerMediaUrl(amu);
        String updated = j.optString("updatedAt", null);
        if (updated != null && !updated.isBlank()) {
            try { existing.setUpdatedAt(java.time.Instant.parse(updated)); } catch (Exception ignored) {}
        }
        return existing;
    }

    private static String optTrim(JSONObject j, String key) {
        if (!j.has(key)) return null;
        String v = j.optString(key, null);
        if (v == null) return null;
        v = v.trim();
        return v.isEmpty() ? "" : v; // empty string may indicate "cleared"
    }

    private void bindTable() {
        deckTitle.setText("Deck: " + (deckName == null ? "" : deckName));
        cardTable.setItems(items);
        cardTable.setPlaceholder(new Label("No flashcards."));

        // Show media hint by appending an icon-like marker to text; keep FXML unchanged.
        termCol.setCellFactory(textWithMediaHint(card -> new Pair<>(ns(card.getTerm()), ns(card.getQuestionMediaUrl()))));
        defCol.setCellFactory(textWithMediaHint(card -> new Pair<>(ns(card.getDefinition()), ns(card.getAnswerMediaUrl()))));

        termCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getTerm())));
        defCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getDefinition())));
        updatedCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getUpdatedAt()==null ? "-" : dtf.format(c.getValue().getUpdatedAt())));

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
            @Override protected void updateItem(Flashcard card, boolean empty) {
                super.updateItem(card, empty);
                setGraphic(empty || card == null ? null : box);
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

    // Simple cell factory that appends a media marker " (📷)" if URL is present or " (img cleared)" if explicitly empty string.
    private Callback<TableColumn<Flashcard, String>, TableCell<Flashcard, String>> textWithMediaHint(java.util.function.Function<Flashcard, Pair<String,String>> extractor) {
        return col -> new TableCell<>() {
            @Override protected void updateItem(String ignored, boolean empty) {
                super.updateItem(ignored, empty);
                if (empty) { setText(null); setTooltip(null); return; }
                Flashcard row = getTableView().getItems().get(getIndex());
                Pair<String,String> p = extractor.apply(row);
                String text = p.first;
                String url  = p.second;
                String marker = "";
                if (url != null) {
                    if (url.isEmpty()) marker = " (img cleared)";
                    else marker = " (📷)";
                }
                setText((text == null || text.isBlank()) ? marker.trim() : (text + marker));
                if (url != null && !url.isEmpty()) {
                    setTooltip(new Tooltip(url));
                } else {
                    setTooltip(null);
                }
            }
        };
    }

    private static final class Pair<A,B> {
        final A first; final B second;
        Pair(A a, B b) { this.first=a; this.second=b; }
    }

    private void reload() {
        try {
            var cards = flashcardService.listByDeckStr(deckId);
            items.setAll(cards);
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Failed to load flashcards", ex.getMessage());
        }
    }

    private void onAdd() {
        Flashcard created = openForm(null);
        if (created == null) return;
        // Prefer reload to ensure server-side defaults/audit are reflected
        reload();
    }

    private void onEdit(Flashcard row) {
        if (row == null) return;
        Flashcard saved = openForm(row);
        if (saved == null) return;
        // Keep table in sync with server-calculated timestamps
        reload();
    }

    private void onDelete(Flashcard row) {
        if (row == null) return;
        var a = new Alert(Alert.AlertType.CONFIRMATION, "Delete this flashcard?", ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText("Confirm delete");
        var res = a.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;
        try {
            flashcardService.deleteStr(row.getId());
            items.remove(row);
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Delete failed", ex.getMessage());
        }
    }

    private Flashcard openForm(Flashcard existing) {
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/flashcard-form.fxml"));
            DialogPane pane = loader.load();
            var controller = (FlashcardFormController) loader.getController();
            controller.setServices(flashcardService);
            controller.setContext(deckId, existing);

            Dialog<Flashcard> dialog = new Dialog<>();
            dialog.setTitle(existing == null ? "Add Flashcard" : "Edit Flashcard");
            dialog.setDialogPane(pane);
            dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);

            Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
            ok.disableProperty().bind(controller.validProperty().not());

            dialog.setResultConverter(bt -> {
                if (bt != ButtonType.OK) return null;
                // The form’s submitAndReturn already constructs DTOs and calls service
                return controller.submitAndReturn();
            });

            return dialog.showAndWait().orElse(null);
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
            return null;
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
