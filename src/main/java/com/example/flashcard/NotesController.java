package com.example.flashcard;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import org.json.JSONArray;
import org.json.JSONObject;

import java.awt.Desktop;
import java.net.URI;
import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class NotesController {

    @FXML private GridPane cards;
    @FXML private ToggleButton myNotesToggle;
    @FXML private ToggleButton publicNotesToggle; // shows "Shared Notes" in UI text if desired
    @FXML private Button addNoteButton; // optional in FXML; null-safe below
    @FXML private HBox dashboardButton;
    @FXML private HBox flashcardButton;
    @FXML private HBox quizzesButton;
    @FXML private HBox messagingButton;

    private final List<JSONObject> items = new ArrayList<>();
    private boolean showingMine = false;

    @FXML
    private void initialize() {
        if (cards == null) {
            throw new IllegalStateException("cards GridPane not wired");
        }
        if (myNotesToggle != null) {
            myNotesToggle.setOnAction(e -> {
                if (!showingMine) loadMy();
            });
        }
        if (publicNotesToggle != null) {
            publicNotesToggle.setOnAction(e -> {
                if (showingMine) loadShared();
            });
        }
        if (addNoteButton != null) {
            addNoteButton.setOnAction(e -> openCreateDialog());
        }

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

        if(dashboardButton != null){

            var s = Session.getInstance();
            // Prefer role from session; if missing, derive from JWT payload once
            if (s.getRole() == null || s.getRole().isBlank()) {
                s.applyRoleFromTokenIfMissing();
            }
            boolean isGuardian = s.isRole("Guardian");

            javafx.scene.Node src = dashboardButton;
            if (isGuardian) {
                dashboardButton.setOnMouseClicked(e->
                    SceneNavigator.switchScene(src, SceneNavigator.GUARDIAN_DASHBOARD, "Dashboard"));
            } else {
                dashboardButton.setOnMouseClicked(e->
                        SceneNavigator.switchScene(src, SceneNavigator.GENERAL_DASHBOARD, "Dashboard"));
            }

        }

    }

    private void loadMy() {
        showingMine = true;
        if (myNotesToggle != null) myNotesToggle.setSelected(true);
        if (publicNotesToggle != null) publicNotesToggle.setSelected(false);

        new Thread(() -> {
            try {
                var req = ApiClient.getAuthJson("/notes");
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var arr = new JSONArray(resp.body());
                    var list = jsonList(arr);
                    Platform.runLater(() -> {
                        items.clear();
                        items.addAll(list);
                        render(items);
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }).start();
    }

    // "Shared" replaces "Public" to match note_visibility enum ('private','shared')
    private void loadShared() {
        showingMine = false;
        if (publicNotesToggle != null) publicNotesToggle.setSelected(true);
        if (myNotesToggle != null) myNotesToggle.setSelected(false);

        new Thread(() -> {
            try {
                // Backend should expose /notes/shared which returns visibility='shared'
                var req = ApiClient.json("/notes/shared").GET().build();
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var arr = new JSONArray(resp.body());
                    var list = jsonList(arr);
                    Platform.runLater(() -> {
                        items.clear();
                        items.addAll(list);
                        render(items);
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }).start();
    }

    private void render(List<JSONObject> notes) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> render(notes));
            return;
        }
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

        var head = new HBox();
        var title = new Label(snippet(n.optString("text_content","Untitled"), 40));
        title.getStyleClass().add("card-title");
        var spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        var badge = new Label(n.optString("category","General"));
        badge.getStyleClass().add("badge-pink");
        head.getChildren().addAll(title, spacer, badge);

        var created = n.optString("created_at","");
        var date = new Label(formatWhen(created));
        date.getStyleClass().add("date");

        var bodyText = new Text(n.optString("text_content",""));
        bodyText.wrappingWidthProperty().set(320);

        // Optionally show media_url if present
        String media = n.optString("media_url","").trim();
        Hyperlink mediaLink = null;
        if (!media.isBlank()) {
            mediaLink = new Hyperlink("Media");
            String url = media;
            mediaLink.setOnAction(evt -> openExternal(url));
        }

        // Show visibility explicitly so it's obvious what is shared vs private
        var meta = new Label("Visibility: " + n.optString("visibility","private"));
        meta.getStyleClass().add("meta");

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

        box.getChildren().addAll(head, date, bodyText);
        if (mediaLink != null) box.getChildren().add(mediaLink);
        box.getChildren().addAll(meta, actions);
        return box;
    }

    private void viewNote(JSONObject n) {
        var content = new TextArea(n.optString("text_content",""));
        content.setWrapText(true);
        content.setEditable(false);
        content.setPrefRowCount(12);

        var dialog = new Dialog<>();
        dialog.setTitle("Note");
        var pane = new VBox(10,
                new Label("Created: " + formatWhen(n.optString("created_at",""))),
                content
        );
        pane.setPadding(new Insets(10));
        dialog.getDialogPane().setContent(pane);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private void openCreateDialog() {
        var dialog = new Dialog<JSONObject>();
        dialog.setTitle("Create Note");

        var content = new VBox(10);
        content.setPadding(new Insets(10));
        var ta = new TextArea();
        ta.setPromptText("Write your note...");
        ta.setWrapText(true);
        ta.setPrefRowCount(10);

        var mediaField = new TextField();
        mediaField.setPromptText("Media URL (optional)");

        // Use enum values: private/shared
        var visibility = new ChoiceBox<String>();
        visibility.getItems().addAll("private", "shared");
        visibility.getSelectionModel().select("private");

        content.getChildren().addAll(new Label("Text"), ta, new Label("Media URL"), mediaField, new Label("Visibility"), visibility);

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        dialog.setResultConverter(bt -> {
            if (bt == ButtonType.OK) {
                var text = trimOrEmpty(ta.getText());
                var media = trimOrEmpty(mediaField.getText());
                if (text.isBlank() && media.isBlank()) {
                    showError("Please add text or media URL");
                    return null;
                }
                var obj = new JSONObject();
                obj.put("text_content", text);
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
                    Platform.runLater(() -> {
                        if (showingMine) loadMy(); else loadShared();
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            } finally {
                Platform.runLater(() -> { if (addNoteButton != null) addNoteButton.setDisable(false); });
            }
        }).start();
    }

    private void openEditDialog(JSONObject original) {
        var dialog = new Dialog<JSONObject>();
        dialog.setTitle("Edit Note");

        var content = new VBox(10);
        content.setPadding(new Insets(10));

        var ta = new TextArea(original.optString("text_content",""));
        ta.setWrapText(true);
        ta.setPrefRowCount(10);

        var mediaField = new TextField(original.optString("media_url",""));
        mediaField.setPromptText("Media URL (optional)");

        var visibility = new ChoiceBox<String>();
        visibility.getItems().addAll("private", "shared");
        visibility.getSelectionModel().select(original.optString("visibility","private"));

        content.getChildren().addAll(new Label("Text"), ta, new Label("Media URL"), mediaField, new Label("Visibility"), visibility);

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        dialog.setResultConverter(bt -> {
            if (bt == ButtonType.OK) {
                var text = trimOrEmpty(ta.getText());
                var media = trimOrEmpty(mediaField.getText());
                var obj = new JSONObject();
                obj.put("text_content", text);
                obj.put("visibility", visibility.getSelectionModel().getSelectedItem());
                if (!media.isBlank()) obj.put("media_url", media); else obj.put("media_url", JSONObject.NULL);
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
                    Platform.runLater(() -> {
                        replaceInItems(noteId, updated);
                        render(items);
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }).start();
    }

    private void confirmAndDelete(JSONObject n) {
        int noteId = n.optInt("note_id", -1);
        if (noteId <= 0) { showError("Missing note_id"); return; }

        var alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete this note? This cannot be undone.", ButtonType.CANCEL, ButtonType.OK);
        alert.setHeaderText("Confirm Delete");
        alert.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) doDelete(noteId);
        });
    }

    private void doDelete(int noteId) {
        new Thread(() -> {
            try {
                var req = ApiClient.deleteAuth("/notes/" + noteId);
                HttpResponse<String> resp = ApiClient.http().send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200 || resp.statusCode() == 204) {
                    Platform.runLater(() -> {
                        removeFromItems(noteId);
                        render(items);
                    });
                } else {
                    Platform.runLater(() -> showError(fromServer(resp)));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showError("Network error: " + e.getMessage()));
            }
        }).start();
    }

    // Utilities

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

    private String snippet(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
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

    private String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private void openExternal(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            } else {
                new Alert(Alert.AlertType.INFORMATION, url, ButtonType.OK).showAndWait();
            }
        } catch (Exception ex) {
            showError("Failed to open link: " + ex.getMessage());
        }
    }
}
