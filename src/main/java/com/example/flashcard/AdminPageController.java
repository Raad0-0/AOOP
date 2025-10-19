package com.example.flashcard;

import com.example.flashcard.model.User;
import com.example.flashcard.service.UserService;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

public class AdminPageController {

    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> idCol, nameCol, emailCol, guardianIdCol, gradeCol, createdAtCol, updatedAtCol;
    @FXML private TableColumn<User, String> roleCol;
    @FXML private TableColumn<User, User> actionsCol;
    @FXML private Pagination usersPagination;
    @FXML private Label errorLabel;
    @FXML private Button logoutButton;

    private final ObservableList<User> data = FXCollections.observableArrayList();

    private UserService userService;

    public void setUserService(UserService service) {
        this.userService = service;
    }

    @FXML
    public void initialize() {
        usersTable.setItems(data);
        usersPagination.setPageFactory(this::onPageChange);
        logoutButton.setOnAction(e -> logout());

        idCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getId()));
        nameCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getName()));
        emailCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getEmail()));
        guardianIdCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getGuardianId()));
        gradeCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getGrade()));
        createdAtCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getCreatedAt()));
        updatedAtCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getUpdatedAt()));
        roleCol.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getRole()));

        actionsCol.setCellValueFactory(param -> new ReadOnlyObjectWrapper<>(param.getValue()));
        actionsCol.setStyle("-fx-alignment: CENTER;");
        actionsCol.setCellFactory(col -> new TableCell<>() {
            private final ComboBox<String> roleCombo = new ComboBox<>(FXCollections.observableArrayList("Kid","Student","Guardian"));
            private final Button removeBtn = new Button("Remove");
            private final HBox actionBox = new HBox(8, roleCombo, removeBtn);

            {
                roleCombo.setMinWidth(80);
                removeBtn.setMinWidth(60);
                removeBtn.setStyle("-fx-background-color: #e66;");
                roleCombo.setOnAction(e -> changeRole());
                removeBtn.setOnAction(e -> removeUser());
            }

            @Override
            protected void updateItem(User user, boolean empty) {
                super.updateItem(user, empty);
                if (empty || user == null) {
                    setGraphic(null);
                } else {
                    roleCombo.setValue(user.getRole());
                    setGraphic(actionBox);
                }
            }

            private void changeRole() {
                User user = getTableView().getItems().get(getIndex());
                String newRole = roleCombo.getValue();
                if (newRole.equals(user.getRole())) return;

                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        try {
                            User updated = userService.updateUserRole(user.getId(), newRole);
                            Platform.runLater(() -> {
                                user.setRole(updated.getRole());
                                user.setUpdatedAt(updated.getUpdatedAt());
                                errorLabel.setText("");
                                usersTable.refresh();
                            });
                        } catch (Exception e) {
                            Platform.runLater(() -> showError("Failed to update role: " + e.getMessage()));
                        }
                        return null;
                    }
                };
                new Thread(task).start();
            }

            private void removeUser() {
                User user = getTableView().getItems().get(getIndex());
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        try {
                            userService.deleteUser(user.getId());
                            Platform.runLater(() -> {
                                data.remove(user);
                                errorLabel.setText("");
                            });
                        } catch (Exception e) {
                            Platform.runLater(() -> showError("Failed to delete user: " + e.getMessage()));
                        }
                        return null;
                    }
                };
                new Thread(task).start();
            }
        });

        // Just load all users (no search)
        reloadUsers();
    }

    public void reloadUsers() {
        if (userService == null) {
            showError("UserService not set");
            return;
        }
        Task<List<User>> task = new Task<>() {
            @Override
            protected List<User> call() throws Exception {
                return userService.listAllUsers();
            }
        };
        task.setOnSucceeded(ev -> {
            List<User> users = task.getValue();
            data.setAll(users);
            errorLabel.setText("");
        });
        task.setOnFailed(ev -> showError("Failed to load users: " + task.getException().getMessage()));
        new Thread(task).start();
    }

    private VBox onPageChange(int pageIndex) {
        reloadUsers();
        return new VBox();
    }

    private void logout() {
        Session.getInstance().clear();
        SceneNavigator.switchScene(logoutButton, SceneNavigator.LOGIN, "Login");
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
    }
}
