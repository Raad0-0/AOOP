package com.example.flashcard;

import com.example.flashcard.rt.RealTimeClient;
import com.example.flashcard.service.http.HttpMessagingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.net.http.HttpClient;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

public final class MessagingController {

    // Left panel
    @FXML private VBox conversationsBox;
    @FXML private TextField searchField;
    @FXML private Button newConvBtn;

    // Right panel
    @FXML private Label chatTitle;
    @FXML private Label chatSubtitle;
    @FXML private ScrollPane streamScroll;
    @FXML private VBox messagesBox;
    @FXML private TextField messageField;
    @FXML private Button sendBtn;

    // Optional top nav
    @FXML private Button dashboardNav;
    @FXML private Button flashcardNav;
    @FXML private Button quizzesNav;
    @FXML private Button messagingNav;
    @FXML private Button notesNav;

    private final VBox searchResults = new VBox(4);

    private HttpMessagingService svc;
    private RealTimeClient rt;
    private Integer currentConvId;

    private final List<Map<String,Object>> conversations = new ArrayList<>();

    // Dedupe: remember message ids rendered in current thread
    private final Set<Integer> seenMessageIds = new HashSet<>();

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
        if (notesNav != null)
            notesNav.setOnAction(e -> SceneNavigator.switchScene((javafx.scene.Node)e.getSource(),
                    SceneNavigator.NOTE, "Notes"));


        // Services
        HttpClient http = ApiClient.http();
        ObjectMapper om = new ObjectMapper();
        String base = ApiClient.baseUrl();
        Supplier<String> token = ApiClient::token;
        svc = new HttpMessagingService(http, om, base, token);

        // Real-time
        rt = new RealTimeClient();
        rt.connect(base);

        // Ensure single listener and dedupe incoming events
        rt.off("msg:new");
        rt.on("msg:new", args -> {
            if (args.length == 0 || !(args[0] instanceof org.json.JSONObject jo)) return;
            Map<String,Object> msg = jo.toMap();
            Integer convId = asInt(msg.get("conversationId"));
            if (!Objects.equals(currentConvId, convId)) return;

            Integer msgId = asInt(msg.get("id"));
            if (msgId != null && !seenMessageIds.add(msgId)) return;

            Platform.runLater(() -> {
                appendMessage(msg);
                scrollToBottom();
            });
        });

        // UI actions
        sendBtn.setOnAction(e -> sendMessage());
        messageField.setOnAction(e -> sendMessage());
        if (newConvBtn != null) newConvBtn.setOnAction(e -> createConversationDialog());

        // Search dropdown
        hookSearch();

        // Load conversations
        loadConversations();
    }

    private void hookSearch() {
        searchResults.getStyleClass().add("search-dropdown");
        searchResults.setVisible(false);
        searchResults.setManaged(false);

        // Insert dropdown under search field (within the left panel VBox)
        Node fieldParent = searchField.getParent();
        VBox panelVBox = null;
        if (fieldParent != null && fieldParent.getParent() instanceof VBox v) panelVBox = v;
        if (panelVBox != null) {
            int insertAt = panelVBox.getChildren().indexOf(searchField) + 1;
            if (!panelVBox.getChildren().contains(searchResults)) panelVBox.getChildren().add(insertAt, searchResults);
        } else {
            conversationsBox.getChildren().add(0, searchResults);
        }

        searchField.textProperty().addListener((obs, ov, nv) -> {
            String q = nv == null ? "" : nv.trim();
            if (q.length() < 2) {
                searchResults.getChildren().clear();
                searchResults.setVisible(false);
                searchResults.setManaged(false);
                return;
            }
            new Thread(() -> {
                try {
                    List<Map<String,Object>> users = svc.searchUsersByEmail(q);
                    Platform.runLater(() -> renderUserResults(users));
                } catch (Exception ignore) {
                    Platform.runLater(() -> {
                        searchResults.getChildren().setAll(new Label("Search failed"));
                        searchResults.setVisible(true);
                        searchResults.setManaged(true);
                    });
                }
            }, "user-search").start();
        });
    }

    private void renderUserResults(List<Map<String,Object>> users) {
        searchResults.getChildren().clear();
        if (users == null || users.isEmpty()) {
            searchResults.getChildren().add(new Label("No matches"));
        } else {
            for (Map<String,Object> u : users) {
                int id = asInt(u.get("id"));
                String name = String.valueOf(u.getOrDefault("name", ""));
                String email = String.valueOf(u.getOrDefault("email", ""));
                String label = name.isBlank() ? email : name + (email.isBlank() ? "" : " • " + email);
                Label row = new Label(label);
                row.getStyleClass().add("search-item");
                row.setOnMouseClicked(e -> openOneToOne(id, label));
                searchResults.getChildren().add(row);
            }
        }
        searchResults.setVisible(true);
        searchResults.setManaged(true);
    }

    private void openOneToOne(int peerId, String peerLabel) {
        searchResults.setVisible(false);
        searchResults.setManaged(false);
        new Thread(() -> {
            try {
                int convId = svc.openOrCreateOneToOne(peerId);
                Platform.runLater(() -> {
                    boolean exists = conversations.stream().anyMatch(c -> Objects.equals(asInt(c.get("id")), convId));
                    if (!exists) {
                        Map<String,Object> entry = new HashMap<>();
                        entry.put("id", convId);
                        entry.put("title", peerLabel);
                        entry.put("lastText", "");
                        conversations.add(0, entry);
                    }
                    renderConversations("");
                    openConversation(convId, peerLabel);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> messagesBox.getChildren().add(errorTile("Open failed: " + ex.getMessage())));
            }
        }, "open-1to1").start();
    }

    private void loadConversations() {
        conversationsBox.getChildren().setAll(placeholder("Loading conversations..."));
        new Thread(() -> {
            try {
                List<Map<String,Object>> list = svc.listConversations();
                Platform.runLater(() -> {
                    conversations.clear();
                    conversations.addAll(list);
                    renderConversations("");
                });
            } catch (SecurityException se) {
                Platform.runLater(() -> SceneNavigator.switchScene(conversationsBox, SceneNavigator.LOGIN, "Login"));
            } catch (Exception ex) {
                Platform.runLater(() -> conversationsBox.getChildren().setAll(errorTile("Failed to load: " + ex.getMessage())));
            }
        }, "msg-conv-load").start();
    }

    private void renderConversations(String query) {
        conversationsBox.getChildren().remove(searchResults);
        conversationsBox.getChildren().clear();
        String q = query == null ? "" : query.trim().toLowerCase();
        int count = 0;
        for (Map<String,Object> c : conversations) {
            String title = String.valueOf(c.getOrDefault("title",""));
            String lastText = String.valueOf(c.getOrDefault("lastText",""));
            int unread = asInt(c.get("unread")) == null ? 0 : asInt(c.get("unread"));

            if (!q.isEmpty() && !(title.toLowerCase().contains(q) || lastText.toLowerCase().contains(q))) continue;

            VBox item = new VBox(2);
            item.getStyleClass().add(Objects.equals(currentConvId, asInt(c.get("id"))) ? "conv-item-active" : "conv-item");

            Label titleL = new Label(title.isBlank() ? "Conversation" : title);
            titleL.getStyleClass().add("conv-title");
            if (unread > 0) titleL.getStyleClass().add("conv-title-unread");

            Label snippetL = new Label(snippet(lastText, 64));
            snippetL.getStyleClass().add("conv-snippet");
            if (unread > 0) snippetL.getStyleClass().add("conv-snippet-unread");

            // Optional unread badge
            if (unread > 0) {
                Label badge = new Label(String.valueOf(unread));
                badge.getStyleClass().add("unread-badge");
                HBox row = new HBox(8, titleL, badge);
                item.getChildren().addAll(row, snippetL);
            } else {
                item.getChildren().addAll(titleL, snippetL);
            }

            item.setOnMouseClicked(e -> openConversation(asInt(c.get("id")), title));
            conversationsBox.getChildren().add(item);
            count++;
        }
        if (count == 0) conversationsBox.getChildren().add(placeholder("No conversations"));

        // Reinsert dropdown holder
        if (searchResults.getParent() == null) {
            conversationsBox.getChildren().add(0, searchResults);
            searchResults.setVisible(false);
            searchResults.setManaged(false);
        }
    }

    private void openConversation(Integer convId, String title) {
        if (convId == null) return;

        if (currentConvId != null) rt.emit("conv:leave", currentConvId);
        currentConvId = convId;

        chatTitle.setText(title == null || title.isBlank() ? "Conversation" : title);
        chatSubtitle.setText("");
        messagesBox.getChildren().clear();

        // Reset dedupe for this thread
        seenMessageIds.clear();

        rt.emit("conv:join", convId);

        messagesBox.getChildren().add(placeholder("Loading messages..."));
        new Thread(() -> {
            try {
                List<Map<String,Object>> msgs = svc.listMessages(convId, null, 100);
                Platform.runLater(() -> {
                    messagesBox.getChildren().clear();
                    for (Map<String,Object> m : msgs) {
                        Integer id = asInt(m.get("id"));
                        if (id != null) seenMessageIds.add(id); // seed dedupe from history
                        appendMessage(m);
                    }
                    scrollToBottom();
                });
                // Clear unread on server and refresh left list to remove bolding
                svc.markRead(convId);
                List<Map<String,Object>> refreshed = svc.listConversations();
                Platform.runLater(() -> {
                    conversations.clear();
                    conversations.addAll(refreshed);
                    renderConversations("");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    messagesBox.getChildren().clear();
                    messagesBox.getChildren().add(errorTile("Failed to load: " + ex.getMessage()));
                });
            }
        }, "msg-thread-load").start();
    }

    private void sendMessage() {
        if (currentConvId == null) return;
        String text = messageField.getText();
        if (text == null || text.isBlank()) return;
        messageField.clear();

        // Do not append locally; rely on broadcast msg:new
        new Thread(() -> {
            try {
                svc.sendMessage(currentConvId, text);
            } catch (Exception ex) {
                Platform.runLater(() -> messagesBox.getChildren().add(errorTile("Send failed: " + ex.getMessage())));
            }
        }, "msg-send").start();
    }

    private void appendMessage(Map<String,Object> m) {
        Integer senderId = asInt(m.get("senderId"));
        String text = String.valueOf(m.getOrDefault("text",""));
        String time = formatTime(String.valueOf(m.get("sentAt")));

        boolean mine = false; // TODO: compare senderId to current user id if available
        Node bubble = mine ? outgoingBubble(text, time) : incomingBubble("User " + senderId, text, time);
        messagesBox.getChildren().add(bubble);
    }

    /* ---------- UI helpers ---------- */

    private Node placeholder(String msg) {
        Label l = new Label(msg);
        l.getStyleClass().add("muted");
        VBox box = new VBox(l);
        box.setPadding(new Insets(8));
        return box;
    }

    private Node errorTile(String msg) {
        Label l = new Label(msg == null ? "Error" : msg);
        l.getStyleClass().add("error-text");
        VBox box = new VBox(l);
        box.setPadding(new Insets(8));
        return box;
    }

    private Node incomingBubble(String name, String text, String time) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.TOP_LEFT);

        Region avatar = new Region();
        avatar.getStyleClass().add("avatar");
        avatar.setPrefSize(28,28);

        VBox col = new VBox(3);
        Label nameL = new Label(name == null ? "" : name);
        nameL.getStyleClass().add("name");
        Label body = new Label(text == null ? "" : text);
        body.setWrapText(true);
        body.getStyleClass().add("bubble-in");
        Label ts = new Label(time == null ? "" : time);
        ts.getStyleClass().add("timestamp");

        col.getChildren().addAll(nameL, body, ts);
        row.getChildren().addAll(avatar, col);
        return row;
    }

    private Node outgoingBubble(String text, String time) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.TOP_RIGHT);

        VBox col = new VBox(3);
        col.setAlignment(Pos.TOP_RIGHT);
        Label body = new Label(text == null ? "" : text);
        body.setWrapText(true);
        body.getStyleClass().add("bubble-out");
        Label ts = new Label(time == null ? "" : time);
        ts.getStyleClass().add("timestamp-right");

        Region avatar = new Region();
        avatar.getStyleClass().add("avatar");
        avatar.setPrefSize(28,28);

        col.getChildren().addAll(body, ts);
        row.getChildren().addAll(col, avatar);
        return row;
    }

    private void scrollToBottom() {
        if (streamScroll != null) Platform.runLater(() -> streamScroll.setVvalue(1.0));
    }

    private static Integer asInt(Object o) {
        try { return o == null ? null : Integer.parseInt(String.valueOf(o)); }
        catch (Exception e) { return null; }
    }

    private static String snippet(String s, int max) {
        if (s == null) return "";
        String t = s.replace('\n',' ').trim();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }

    private static String formatTime(String iso) {
        try {
            var odt = OffsetDateTime.parse(iso);
            return odt.toLocalTime().format(DateTimeFormatter.ofPattern("hh:mm a"));
        } catch (Exception e) {
            return "";
        }
    }

    private void createConversationDialog() {
        // Optional future improvement
        loadConversations();
    }
}
