package com.example.flashcard;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/* Requires an app-wide RealTimeClient similar to the one used in Messaging.
   Server must emit to room "notes:shared" on:
   - note:created (for newly created shared notes)
   - note:promoted (for visibility flips to 'shared')
   - note:updated
   - note:deleted  { note_id }
*/

public final class NotesController {

    @FXML private GridPane cards;
    @FXML private ToggleButton myNotesToggle;
    @FXML private ToggleButton publicNotesToggle;
    @FXML private Button addNoteButton;
    @FXML private HBox dashboardButton;
    @FXML private HBox flashcardButton;
    @FXML private HBox quizzesButton;
    @FXML private HBox messagingButton;

    @FXML private Button dashboardNav;
    @FXML private Button flashcardNav;
    @FXML private Button quizzesNav;
    @FXML private Button messagingNav;

    private final List<JSONObject> items = new ArrayList<>();
    private boolean showingMine = false;

    // Realtime
    private com.example.flashcard.rt.RealTimeClient rt;
    private boolean sharedRealtimeOn = false;

    @FXML
    private void initialize() {
        if (cards == null) throw new IllegalStateException("cards GridPane not wired");

        // Realtime client
        rt = new com.example.flashcard.rt.RealTimeClient();
        rt.connect(ApiClient.baseUrl());

        if (myNotesToggle != null) myNotesToggle.setOnAction(e -> { if (!showingMine) loadMy(); });
        if (publicNotesToggle != null) publicNotesToggle.setOnAction(e -> { if (showingMine) loadShared(); });
        if (addNoteButton != null) addNoteButton.setOnAction(e -> openCreateDialog());

        var token = Session.getInstance().getToken();
        if (token != null && !token.isBlank()) loadMy(); else loadShared();

        if (flashcardButton != null) {
            flashcardButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(flashcardButton, SceneNavigator.FLASHDECK, "Flashcards"));
        }
        if (quizzesButton != null) {
            quizzesButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(quizzesButton, SceneNavigator.QUIZZES, "Quizzes"));
        }
        if (messagingButton != null) {
            messagingButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(messagingButton, SceneNavigator.MESSAGING, "Messaging"));
        }
        if (dashboardButton != null) {
            var s = Session.getInstance();
            if (s.getRole() == null || s.getRole().isBlank()) s.applyRoleFromTokenIfMissing();
            boolean isGuardian = s.isRole("Guardian");
            Node src = dashboardButton;
            dashboardButton.setOnMouseClicked(e ->
                    SceneNavigator.switchScene(src,
                            isGuardian ? SceneNavigator.GUARDIAN_DASHBOARD : SceneNavigator.GENERAL_DASHBOARD,
                            "Dashboard"));
        }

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
    }

    /* Data loading */

    private void loadMy() {
        showingMine = true;
        if (myNotesToggle != null) myNotesToggle.setSelected(true);
        if (publicNotesToggle != null) publicNotesToggle.setSelected(false);

        // Leave shared room and detach listeners if active
        if (sharedRealtimeOn) {
            detachSharedRealtime();
            rt.emit("notes:leaveShared", "");
            sharedRealtimeOn = false;
        }

        new Thread(() -> {
            try {
                var req = ApiClient.getAuthJson("/notes");
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var arr = new JSONArray(resp.body());
                    var list = jsonList(arr);
                    Platform.runLater(() -> { items.clear(); items.addAll(list); render(items); });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }, "notes-my-load").start();
    }

    private void loadShared() {
        showingMine = false;
        if (publicNotesToggle != null) publicNotesToggle.setSelected(true);
        if (myNotesToggle != null) myNotesToggle.setSelected(false);

        new Thread(() -> {
            try {
                var req = ApiClient.json("/notes/shared").GET().build();
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var arr = new JSONArray(resp.body());
                    var list = jsonList(arr);
                    Platform.runLater(() -> {
                        items.clear();
                        items.addAll(list);
                        render(items);

                        // Join shared room and attach listeners if not active
                        if (!sharedRealtimeOn) {
                            attachSharedRealtime();
                            rt.emit("notes:joinShared", "");
                            sharedRealtimeOn = true;
                        }
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }, "notes-shared-load").start();
    }

    /* Realtime handlers for Shared tab */

    private void attachSharedRealtime() {
        // Clean slate
        rt.off("note:created");
        rt.off("note:promoted");
        rt.off("note:updated");
        rt.off("note:deleted");

        rt.on("note:created", args -> onSharedAdd(args));
        rt.on("note:promoted", args -> onSharedAdd(args));
        rt.on("note:updated", args -> onSharedUpdate(args));
        rt.on("note:deleted", args -> onSharedDelete(args));
    }

    private void detachSharedRealtime() {
        rt.off("note:created");
        rt.off("note:promoted");
        rt.off("note:updated");
        rt.off("note:deleted");
    }

    private void onSharedAdd(Object[] args) {
        if (!showingMine && args.length > 0 && args[0] instanceof org.json.JSONObject jo) {
            var obj = new JSONObject(jo.toString());
            Platform.runLater(() -> {
                items.add(0, obj);
                render(items);
            });
        }
    }

    private void onSharedUpdate(Object[] args) {
        if (!showingMine && args.length > 0 && args[0] instanceof org.json.JSONObject jo) {
            int id = jo.optInt("note_id", -1);
            if (id <= 0) return;
            var updated = new JSONObject(jo.toString());
            Platform.runLater(() -> {
                replaceInItems(id, updated);
                render(items);
            });
        }
    }

    private void onSharedDelete(Object[] args) {
        if (!showingMine && args.length > 0 && args[0] instanceof org.json.JSONObject jo) {
            int id = jo.optInt("note_id", -1);
            if (id <= 0) return;
            Platform.runLater(() -> {
                removeFromItems(id);
                render(items);
            });
        }
    }

    /* Rendering */

    private void render(List<JSONObject> notes) {
        if (!Platform.isFxApplicationThread()) { Platform.runLater(() -> render(notes)); return; }
        cards.getChildren().clear();
        int colCount = 3;
        int row = 0, col = 0;
        for (var n : notes) {
            var card = makeNoteCard(n);
            cards.add(card, col, row);
            GridPane.setHgrow(card, Priority.ALWAYS);
            col++;
            if (col >= colCount) { col = 0; row++; }
        }
    }

    private VBox makeNoteCard(JSONObject n) {
        var box = new VBox(8);
        box.getStyleClass().add("note-card");
        box.setPadding(new Insets(12));

        // Header with title and badges
        var head = new HBox();
        var title = new Label(snippet(n.optString("text_content","Untitled"), 40));
        title.getStyleClass().add("card-title");
        var spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);

        var badgeBox = new HBox(6);
        var badge = new Label(n.optString("category","General"));
        badge.getStyleClass().add("badge-pink");

        String media = n.optString("media_url","").trim();
        if (isImageUrl(media)) {
            var imgBadge = new Label("🖼");
            imgBadge.getStyleClass().add("badge-icon");
            badgeBox.getChildren().addAll(badge, imgBadge);
        } else {
            badgeBox.getChildren().add(badge);
        }
        head.getChildren().addAll(title, spacer, badgeBox);

        // Date
        var created = n.optString("created_at","");
        var date = new Label(formatWhen(created));
        date.getStyleClass().add("date");

        // Body text only (no image preview in list)
        var bodyText = new Text(n.optString("text_content",""));
        bodyText.wrappingWidthProperty().set(320);

        // Meta: visibility
        var meta = new Label("Visibility: " + n.optString("visibility","private"));
        meta.getStyleClass().add("meta");

        // Actions
        var actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);

        var viewBtn = new Button("👁 view");
        viewBtn.getStyleClass().add("icon-btn");
        viewBtn.setOnAction(event -> viewNote(n));
        actions.getChildren().add(viewBtn);

        if (isOwner(n) && showingMine) {
            var editBtn = new Button("✏ edit");
            editBtn.getStyleClass().add("icon-btn");
            editBtn.setOnAction(evt -> openEditDialog(n));

            var delBtn = new Button("🗑 delete");
            delBtn.getStyleClass().add("danger-btn");
            delBtn.setOnAction(evt -> confirmAndDelete(n));

            actions.getChildren().addAll(editBtn, delBtn);
        }

        box.getChildren().addAll(head, date, bodyText, meta, actions);
        return box;
    }

    private void viewNote(JSONObject n) {
        // Header: title + meta
        String createdAt = formatWhen(n.optString("created_at",""));
        String category = n.optString("category","General");
        String visibility = n.optString("visibility","private");

        Label titleL = new Label(snippet(n.optString("text_content","Untitled"), 72));
        titleL.getStyleClass().add("vn-title");

        HBox meta = new HBox(10);
        Label cat = new Label(category);
        cat.getStyleClass().add("vn-badge");
        Label vis = new Label(visibility.equals("shared") ? "Shared" : "Private");
        vis.getStyleClass().add(visibility.equals("shared") ? "vn-chip-shared" : "vn-chip-private");
        Label date = new Label(createdAt);
        date.getStyleClass().add("vn-meta");
        meta.getChildren().addAll(cat, vis, new Label("•"), date);

        VBox header = new VBox(6, titleL, meta);
        header.getStyleClass().add("vn-header");

        // Content: optional image + body
        VBox contentBox = new VBox(12);
        contentBox.getStyleClass().add("vn-content");

        String media = n.optString("media_url","").trim();
        if (isImageUrl(media)) {
            ImageView full = new ImageView(new Image(media, true));
            full.setPreserveRatio(true);
            full.setFitWidth(820);   // wider than before for desktop
            full.setFitHeight(480);
            full.getStyleClass().add("vn-image");
            contentBox.getChildren().add(full);
        }

        TextArea body = new TextArea(n.optString("text_content",""));
        body.setWrapText(true);
        body.setEditable(false);
        body.setPrefRowCount(14);
        body.getStyleClass().add("vn-body");
        contentBox.getChildren().add(body);

        // Container in a ScrollPane so long notes are comfy
        ScrollPane scroller = new ScrollPane(contentBox);
        scroller.setPrefViewportHeight(380);
        scroller.setFitToWidth(true);
        scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroller.getStyleClass().add("vn-scroll");

        VBox root = new VBox(12, header, scroller);
        root.getStyleClass().add("vn-root");
        root.setPadding(new Insets(14));

        Dialog<Void> dialog = new Dialog<>();
        dialog.getDialogPane().setPrefWidth(700);
        dialog.getDialogPane().setPrefHeight(540);
        dialog.getDialogPane().setMaxWidth(Region.USE_PREF_SIZE);
        dialog.getDialogPane().setMaxHeight(Region.USE_PREF_SIZE);
        dialog.setTitle("View Note");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().setContent(root);
        dialog.getDialogPane().getStylesheets().add(getClass().getResource("/com/example/flashcard/Style/messaging.css").toExternalForm());
        // If you keep a separate notes CSS, load that instead:
        // dialog.getDialogPane().getStylesheets().add(getClass().getResource("/com/example/flashcard/Style/notes.css").toExternalForm());
        dialog.showAndWait();
    }


    /* Create/Edit/Delete */

    private void openCreateDialog() {
        Dialog<JSONObject> dialog = new Dialog<>();
        dialog.setTitle("Create Note");

        // Title
        Label h = new Label("New Note");
        h.getStyleClass().add("nf-title");

        // Fields
        TextArea ta = new TextArea();
        ta.setPromptText("Write your note...");
        ta.setWrapText(true);
        ta.setPrefRowCount(12);
        ta.getStyleClass().add("nf-text");

        TextField mediaField = new TextField();
        mediaField.setPromptText("Image URL (optional, .png/.jpg/.jpeg/.gif/.bmp/.webp)");
        mediaField.getStyleClass().add("nf-input");

        ChoiceBox<String> visibility = new ChoiceBox<>();
        visibility.getItems().addAll("private","shared");
        visibility.getSelectionModel().select("private");
        visibility.getStyleClass().add("nf-choice");

        // Live image preview
        ImageView preview = new ImageView();
        preview.setPreserveRatio(true);
        preview.setFitWidth(560);
        preview.setFitHeight(320);
        preview.getStyleClass().add("nf-image");
        preview.setVisible(false);

        mediaField.textProperty().addListener((obs, ov, nv) -> {
            String url = trimOrEmpty(nv);
            if (isImageUrl(url)) {
                try {
                    preview.setImage(new Image(url, true));
                    preview.setVisible(true);
                } catch (Exception ignored) {
                    preview.setVisible(false);
                }
            } else {
                preview.setVisible(false);
                preview.setImage(null);
            }
        });

        // Form layout
        GridPane form = new GridPane();
        form.getStyleClass().add("nf-form");
        form.setHgap(10); form.setVgap(8);
        int r = 0;
        form.add(new Label("Text"), 0, r); form.add(ta, 1, r++);
        form.add(new Label("Image URL"), 0, r); form.add(mediaField, 1, r++);
        form.add(new Label("Visibility"), 0, r); form.add(visibility, 1, r++);

        VBox body = new VBox(12, h, form, preview);
        body.getStyleClass().add("nf-root");
        body.setPadding(new Insets(14));

        dialog.getDialogPane().setContent(body);
        ButtonType cancel = ButtonType.CANCEL;
        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(cancel, save);

        // Load stylesheet
        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/com/example/flashcard/Style/notes.css").toExternalForm()
        );

        // Validation: require text or image URL
        Node saveBtn = dialog.getDialogPane().lookupButton(save);
        saveBtn.disableProperty().bind(
                ta.textProperty().isEmpty().and(mediaField.textProperty().isEmpty())
        );

        dialog.setResultConverter(bt -> {
            if (bt == save) {
                String text = trimOrEmpty(ta.getText());
                String media = trimOrEmpty(mediaField.getText());
                JSONObject obj = new JSONObject();
                if (!text.isBlank()) obj.put("text_content", text);
                if (!media.isBlank()) obj.put("media_url", media);
                obj.put("visibility", visibility.getSelectionModel().getSelectedItem());
                return obj;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(this::doCreate);
    }


    private void doCreate(JSONObject payload) {
        if (addNoteButton != null) addNoteButton.setDisable(true);
        new Thread(() -> {
            try {
                var req = ApiClient.postJsonAuth("/notes", payload);
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 201 || resp.statusCode() == 200) {
                    Platform.runLater(() -> { if (showingMine) loadMy(); else loadShared(); });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            } finally {
                Platform.runLater(() -> { if (addNoteButton != null) addNoteButton.setDisable(false); });
            }
        }, "note-create").start();
    }

    private void openEditDialog(JSONObject original) {
        Dialog<JSONObject> dialog = new Dialog<>();
        dialog.setTitle("Edit Note");

        Label h = new Label("Edit Note");
        h.getStyleClass().add("nf-title");

        TextArea ta = new TextArea(original.optString("text_content",""));
        ta.setWrapText(true);
        ta.setPrefRowCount(12);
        ta.getStyleClass().add("nf-text");

        TextField mediaField = new TextField(original.optString("media_url",""));
        mediaField.setPromptText("Image URL (optional)");
        mediaField.getStyleClass().add("nf-input");

        ChoiceBox<String> visibility = new ChoiceBox<>();
        visibility.getItems().addAll("private","shared");
        visibility.getSelectionModel().select(original.optString("visibility","private"));
        visibility.getStyleClass().add("nf-choice");

        ImageView preview = new ImageView();
        preview.setPreserveRatio(true);
        preview.setFitWidth(560);
        preview.setFitHeight(320);
        preview.getStyleClass().add("nf-image");
        String initUrl = trimOrEmpty(original.optString("media_url",""));
        if (isImageUrl(initUrl)) {
            preview.setImage(new Image(initUrl, true));
            preview.setVisible(true);
        } else {
            preview.setVisible(false);
        }
        mediaField.textProperty().addListener((obs, ov, nv) -> {
            String url = trimOrEmpty(nv);
            if (isImageUrl(url)) {
                try {
                    preview.setImage(new Image(url, true));
                    preview.setVisible(true);
                } catch (Exception ignored) {
                    preview.setVisible(false);
                }
            } else {
                preview.setVisible(false);
                preview.setImage(null);
            }
        });

        GridPane form = new GridPane();
        form.getStyleClass().add("nf-form");
        form.setHgap(10); form.setVgap(8);
        int r = 0;
        form.add(new Label("Text"), 0, r); form.add(ta, 1, r++);
        form.add(new Label("Image URL"), 0, r); form.add(mediaField, 1, r++);
        form.add(new Label("Visibility"), 0, r); form.add(visibility, 1, r++);

        VBox body = new VBox(12, h, form, preview);
        body.getStyleClass().add("nf-root");
        body.setPadding(new Insets(14));

        dialog.getDialogPane().setContent(body);
        ButtonType cancel = ButtonType.CANCEL;
        ButtonType update = new ButtonType("Update", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(cancel, update);

        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/com/example/flashcard/Style/notes.css").toExternalForm()
        );

        Node updateBtn = dialog.getDialogPane().lookupButton(update);
        // Allow clearing text if image exists, or vice versa
        updateBtn.disableProperty().bind(
                ta.textProperty().isEmpty().and(mediaField.textProperty().isEmpty())
        );

        dialog.setResultConverter(bt -> {
            if (bt == update) {
                String text = trimOrEmpty(ta.getText());
                String media = trimOrEmpty(mediaField.getText());
                JSONObject obj = new JSONObject();
                obj.put("text_content", text);
                obj.put("visibility", visibility.getSelectionModel().getSelectedItem());
                if (!media.isBlank()) obj.put("media_url", media);
                else obj.put("media_url", JSONObject.NULL);
                return obj;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(payload -> doEdit(original, payload));
    }


    private void doEdit(JSONObject original, JSONObject payload) {
        int noteId = original.optInt("note_id", -1);
        if (noteId <= 0) { showError("Missing note_id"); return; }

        new Thread(() -> {
            try {
                var req = ApiClient.putJsonAuth("/notes/" + noteId, payload);
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var updated = new JSONObject(resp.body());
                    Platform.runLater(() -> { replaceInItems(noteId, updated); render(items); });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }, "note-edit").start();
    }

    private void confirmAndDelete(JSONObject n) {
        int noteId = n.optInt("note_id", -1);
        if (noteId <= 0) { showError("Missing note_id"); return; }

        var alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete this note? This cannot be undone.", ButtonType.CANCEL, ButtonType.OK);
        alert.setHeaderText("Confirm Delete");
        alert.showAndWait().ifPresent(bt -> { if (bt == ButtonType.OK) doDelete(noteId); });
    }

    private void doDelete(int noteId) {
        new Thread(() -> {
            try {
                var req = ApiClient.deleteAuth("/notes/" + noteId);
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200 || resp.statusCode() == 204) {
                    Platform.runLater(() -> { removeFromItems(noteId); render(items); });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }, "note-del").start();
    }

    /* Helpers */

    private List<JSONObject> jsonList(JSONArray arr) {
        var list = new ArrayList<JSONObject>(arr.length());
        for (int i = 0; i < arr.length(); i++) list.add(arr.getJSONObject(i));
        return list;
    }

    private String fromServer(HttpResponse<String> resp) {
        String msg = "Error " + resp.statusCode();
        try { msg = new JSONObject(resp.body()).optString("error", msg); } catch (Exception ignored) {}
        return msg;
    }

    private void showError(String msg) {
        var alert = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
        alert.setHeaderText("Operation failed");
        alert.showAndWait();
    }

    private boolean isOwner(JSONObject n) {
        int me = Session.getInstance().getUserId();
        if (me <= 0) return false;
        int creator = n.optInt("creator_id", -1);
        return creator == me;
    }

    private void replaceInItems(int noteId, JSONObject updated) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).optInt("note_id", -1) == noteId) {
                items.set(i, updated);
                return;
            }
        }
    }

    private void removeFromItems(int noteId) {
        items.removeIf(it -> it.optInt("note_id", -1) == noteId);
    }

    private String formatWhen(String iso) {
        try {
            var odt = OffsetDateTime.parse(iso);
            return odt.format(DateTimeFormatter.ofPattern("MMM d, uuuu h:mm a"));
        } catch (Exception e) {
            return iso;
        }
    }

    private String trimOrEmpty(String s) { return s == null ? "" : s.trim(); }

    private boolean isImageUrl(String url) {
        if (url == null) return false;
        String u = url.toLowerCase();
        return (u.startsWith("http://") || u.startsWith("https://")) &&
                (u.endsWith(".png") || u.endsWith(".jpg") || u.endsWith(".jpeg")
                        || u.endsWith(".gif") || u.endsWith(".bmp") || u.endsWith(".webp"));
    }

    private String snippet(String s, int max) {
        if (s == null) return "";
        s = s.trim().replace("\n", " ");
        if (max <= 3) return s.length() <= max ? s : s.substring(0, max);
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
    }
}
