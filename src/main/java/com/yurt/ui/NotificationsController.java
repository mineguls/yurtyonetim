package com.yurt.ui;

import com.yurt.model.Notification;
import com.yurt.service.NotificationService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

/** Bildirimler görünümü (notifications-view.fxml); öğrenci ve personel ortak kullanır. */
public class NotificationsController {

    @FXML private ListView<Notification> notificationList;
    @FXML private Button markAllButton;
    @FXML private Button deleteButton;

    private final NotificationService notificationService = new NotificationService();

    @FXML
    private void initialize() {
        notificationList.setCellFactory(list -> new NotificationCell());

        // Okunmamış bildirime tıklanınca okundu yap
        notificationList.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (n != null && !n.isRead()) {
                UiTasks.runVoid(() -> notificationService.markRead(n.getId()), () -> {
                    n.setRead(true);
                    notificationList.refresh();
                    updateMarkAllButton();
                    UiState.refreshUnreadCount();
                });
            }
        });

        deleteButton.disableProperty().bind(notificationList.getSelectionModel().selectedItemProperty().isNull());
        onRefresh();
    }

    @FXML
    private void onDelete() {
        Notification n = notificationList.getSelectionModel().getSelectedItem();
        if (n == null || !Dialogs.confirm("'" + n.getTitle() + "' bildirimi silinsin mi?")) return;
        UiTasks.runVoid(() -> notificationService.delete(n.getId()), this::onRefresh);
    }

    @FXML
    private void onDeleteRead() {
        if (!Dialogs.confirm("Okunmuş tüm bildirimleriniz silinsin mi?")) return;
        UiTasks.run(notificationService::deleteAllRead, count -> onRefresh());
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(notificationService::getMyNotifications, list -> {
            notificationList.setItems(FXCollections.observableArrayList(list));
            updateMarkAllButton();
            UiState.refreshUnreadCount();
        });
    }

    @FXML
    private void onMarkAllRead() {
        UiTasks.run(notificationService::markAllRead, count -> onRefresh());
    }

    private void updateMarkAllButton() {
        markAllButton.setDisable(notificationList.getItems().stream().allMatch(Notification::isRead));
    }

    /** Başlık, mesaj ve tarihten oluşan bildirim hücresi; okunmamışlar vurgulanır. */
    private class NotificationCell extends ListCell<Notification> {

        private final Label title = new Label();
        private final Label message = new Label();
        private final Label date = new Label();
        private final VBox box = new VBox(3, title, message, date);

        NotificationCell() {
            title.getStyleClass().add("notification-title");
            message.setWrapText(true);
            date.getStyleClass().add("muted");
            // Uzun mesajlar liste genişliğinde alt satıra geçsin
            message.maxWidthProperty().bind(notificationList.widthProperty().subtract(40));
        }

        @Override
        protected void updateItem(Notification n, boolean empty) {
            super.updateItem(n, empty);
            getStyleClass().remove("notification-unread");
            if (empty || n == null) {
                setGraphic(null);
                return;
            }
            title.setText((n.isRead() ? "" : "●  ") + n.getTitle());
            message.setText(n.getMessage());
            date.setText(Formats.dateTime(n.getCreatedAt()));
            if (!n.isRead()) {
                getStyleClass().add("notification-unread");
            }
            setGraphic(box);
        }
    }
}
