package com.example.flashcard;

import com.example.flashcard.model.Deck;
import com.example.flashcard.model.dto.DeckUpdate;
import com.example.flashcard.service.DeckService;
import com.example.flashcard.service.FlashcardService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import org.json.JSONObject; // NEW

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class DecksController {
    @FXML private TextField searchField;
    @FXML private Button addBtn;
    @FXML private Button refreshBtn;
    @FXML private Button backBtn;
    @FXML private BorderPane root; // add fx:id="root" on the top node in decks.fxml (NEW)

    @FXML private TableView<Deck> deckTable;
    @FXML private TableColumn<Deck, String> nameCol;
    @FXML private TableColumn<Deck, String> countCol;
    @FXML private TableColumn<Deck, String> audienceCol;
    @FXML private TableColumn<Deck, String> updatedCol;
    @FXML private TableColumn<Deck, Deck> actionsCol;

    private final ObservableList<Deck> allItems = FXCollections.observableArrayList();
    private final ObservableList<Deck> viewItems = FXCollections.observableArrayList();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private DeckService deckService;
    private FlashcardService flashcardService;

    // Real-time client (NEW)
    private com.example.flashcard.rt.RealTimeClient rt;
    private boolean rtConnected = false;

    public void setServices(DeckService deckService, FlashcardService flashcardService, UUID userId) {
        this.deckService = deckService;
        this.flashcardService = flashcardService;
        bindTable();
        ensureRtConnected(); // NEW
        reload();
    }

    @FXML
    private void initialize() {
        // Clean-up on scene detach (NEW)
        if (root != null) {
            root.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene == null && rt != null) {
                    rt.close();
                    rtConnected = false;
                }
            });
        }
    }

    private void bindTable() {
        deckTable.setItems(viewItems);
        deckTable.setEditable(true);
        deckTable.setPlaceholder(new Label("No decks yet."));

        nameCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getName())));
        nameCol.setCellFactory(TextFieldTableCell.forTableColumn());
        nameCol.setOnEditCommit(evt -> onInlineRename(evt.getRowValue(), evt.getNewValue()));

        countCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(String.valueOf(c.getValue().getCardCount())));
        audienceCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(ns(c.getValue().getAudience())));
        updatedCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().getUpdatedAt() == null ? "-" : dtf.format(c.getValue().getUpdatedAt())
        ));

        actionsCol.setCellValueFactory(param -> new ReadOnlyObjectWrapper<>(param.getValue()));
        actionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button openBtn = new Button("Flashcards");
            private final Button editBtn = new Button("Edit");
            private final Button delBtn = new Button("Delete");
            private final HBox box = new HBox(8, openBtn, editBtn, delBtn);
            {
                openBtn.getStyleClass().addAll("action-btn","action-open");
                editBtn.getStyleClass().addAll("action-btn","action-edit");
                delBtn.getStyleClass().addAll("action-btn","action-del");
                box.getStyleClass().add("actions-box");

                openBtn.setOnAction(e -> onOpen(getTableView().getItems().get(getIndex())));
                editBtn.setOnAction(e -> onEdit(getTableView().getItems().get(getIndex())));
                delBtn.setOnAction(e -> onDelete(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Deck deck, boolean empty) {
                super.updateItem(deck, empty);
                setGraphic(empty || deck == null ? null : box);
            }
        });

        addBtn.setOnAction(e -> onAdd());
        refreshBtn.setOnAction(e -> reload());
        if (searchField != null) {
            searchField.textProperty().addListener((obs, ov, nv) -> applySearch(nv));
        }

        if (backBtn != null) backBtn.setOnAction(e -> {
            // Close socket on explicit back (NEW)
            if (rt != null) rt.close();
            rtConnected = false;
            SceneNavigator.back();
        });
    }

    // Connect once and subscribe (NEW)
    private void ensureRtConnected() {
        if (rtConnected) return;
        rt = new com.example.flashcard.rt.RealTimeClient();
        rt.connect(com.example.flashcard.ApiClient.baseUrl());

        rt.on("deck:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyDeckEvent(evt));
        });
        rt.on("flashcard:changed", args -> {
            JSONObject evt = (JSONObject) args[0];
            javafx.application.Platform.runLater(() -> applyFlashcardEvent(evt));
        });

        rtConnected = true;
    }

    private void applyDeckEvent(JSONObject evt) {
        String type = evt.optString("type");
        switch (type) {
            case "created" -> {
                JSONObject j = evt.optJSONObject("deck");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                // de-dup guard
                for (var existing : allItems) if (id.equals(existing.getId())) return;

                Deck d = new Deck();
                d.setId(id);
                d.setName(j.optString("name", ""));
                d.setDescription(j.optString("description", ""));
                d.setAudience(j.optString("audience", "general_users"));
                d.setCardCount(j.optInt("cardCount", 0));
                allItems.add(0, d);
                applySearch(searchField == null ? "" : searchField.getText());
            }
            case "updated" -> {
                JSONObject j = evt.optJSONObject("deck");
                if (j == null) return;
                String id = String.valueOf(j.opt("id"));
                for (int i = 0; i < allItems.size(); i++) {
                    if (id.equals(allItems.get(i).getId())) {
                        Deck d = allItems.get(i);
                        d.setName(j.optString("name", d.getName()));
                        d.setDescription(j.optString("description", d.getDescription()));
                        d.setAudience(j.optString("audience", d.getAudience()));
                        d.setCardCount(j.optInt("cardCount", d.getCardCount()));
                        // bump to top for visibility
                        allItems.remove(i);
                        allItems.add(0, d);
                        break;
                    }
                }
                applySearch(searchField == null ? "" : searchField.getText());
            }
            case "deleted" -> {
                String id = String.valueOf(evt.opt("id"));
                allItems.removeIf(d -> id.equals(d.getId()));
                applySearch(searchField == null ? "" : searchField.getText());
            }
        }
    }


    private void applyFlashcardEvent(JSONObject evt) {
        String type = evt.optString("type"); // created | updated | deleted
        // server emits { type, deckId, card } on create/update, and { type, deckId, id } on delete
        String deckId = String.valueOf(evt.opt("deckId"));
        if (deckId == null || deckId.isBlank()) return;

        for (int i = 0; i < allItems.size(); i++) {
            if (deckId.equals(allItems.get(i).getId())) {
                Deck d = allItems.get(i);
                int count = d.getCardCount();
                switch (type) {
                    case "created" -> d.setCardCount(count + 1);
                    case "deleted" -> d.setCardCount(Math.max(0, count - 1));
                    case "updated" -> { /* no change */ }
                }
                allItems.set(i, d);
                break;
            }
        }
        applySearch(searchField == null ? "" : searchField.getText());
    }



    private void reload() {
        try {
            var decks = deckService.listMine();
            allItems.setAll(decks);
            applySearch(searchField == null ? "" : searchField.getText());
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Failed to load decks", ex.getMessage());
        }
    }

    private void onAdd() {
        Deck created = openForm(null);
        if (created == null) return;
//        allItems.add(0, created);
//        applySearch(searchField == null ? "" : searchField.getText());
    }

    private void onEdit(Deck row) {
        if (row == null) return;
        Deck saved = openForm(row);
        if (saved == null) return;
        int idx = allItems.indexOf(row);
        if (idx >= 0) allItems.set(idx, saved);
        applySearch(searchField == null ? "" : searchField.getText());
    }

    private void onDelete(Deck row) {
        if (row == null) return;
        var a = new Alert(Alert.AlertType.CONFIRMATION, "Delete deck \"" + ns(row.getName()) + "\"?", ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText("Confirm delete");
        var res = a.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;
        try {
            if (deckService instanceof com.example.flashcard.service.http.HttpDeckService h) {
                h.setCurrentDeckIdStr(row.getId());
            }
            deckService.delete(null);
            allItems.remove(row);
            applySearch(searchField == null ? "" : searchField.getText());
        } catch (SecurityException se) {
            showAuthError(se.getMessage());
        } catch (Exception ex) {
            showError("Delete deck failed", ex.getMessage());
        }
    }

    private void onOpen(Deck row) {
        if (row == null) return;
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/flashcards.fxml"));
            Parent root = loader.load();
            var controller = (FlashcardsController) loader.getController();
            controller.setContext(row.getId(), ns(row.getName()), deckService, flashcardService);
            SceneNavigator.switchScene(deckTable, root, "Flashcards: " + ns(row.getName()));
        } catch (Exception ex) {
            showError("Open flashcards failed", ex.getMessage());
        }
    }

    private void onInlineRename(Deck row, String newName) {
        if (row == null) return;
        try {
            if (deckService instanceof com.example.flashcard.service.http.HttpDeckService h) {
                h.setCurrentDeckIdStr(row.getId());
            }
            DeckUpdate dto = new DeckUpdate(ns(newName), row.getDescription(), row.getAudience());
            Deck saved = deckService.update(null, dto);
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

    private Deck openForm(Deck existing) {
        try {
            var loader = new FXMLLoader(getClass().getResource("/com/example/flashcard/deck-form.fxml"));
            DialogPane pane = loader.load();
            var controller = (DeckFormController) loader.getController();
            controller.setDeckService(deckService);
            controller.setExisting(existing);

            Dialog<Deck> dialog = new Dialog<>();
            dialog.setTitle(existing == null ? "Add Deck" : "Edit Deck");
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
            String name = ns(d.getName()).toLowerCase();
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
