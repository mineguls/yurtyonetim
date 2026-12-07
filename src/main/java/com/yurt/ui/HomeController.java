package com.yurt.ui;

import com.yurt.service.AuthService;
import com.yurt.service.PasswordPolicy;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Öğrenci ve personel ana ekranlarının ortak soyut denetleyicisi:
 * üst bar, menü seçimi, içerik alanına görünüm yükleme, bildirim sayacı ve çıkış.
 */
public abstract class HomeController {

    /** Okunmamış bildirim sayısının otomatik yenilenme aralığı. */
    private static final Duration UNREAD_REFRESH_INTERVAL = Duration.seconds(30);

    @FXML protected Label welcomeLabel;
    @FXML protected Label infoLabel;
    @FXML protected StackPane contentArea;
    @FXML protected ToggleGroup menuGroup;
    @FXML protected ToggleButton notificationsButton;

    private Timeline unreadPoller;

    /** Açık olan ana ekran; içerik görünümlerinin menüdeki başka bir ekrana geçebilmesi için. */
    private static HomeController current;

    /** Alt sınıfların initialize() metodundan çağrılır. */
    protected void initCommon(String welcome, String info) {
        current = this;
        welcomeLabel.setText(welcome);
        infoLabel.setText(info);

        // Seçili menü butonuna tekrar basılınca seçimin kalkmasını engelle
        menuGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null && oldT != null) {
                menuGroup.selectToggle(oldT);
            }
        });

        notificationsButton.textProperty().bind(Bindings.createStringBinding(() -> {
            int n = UiState.unreadCountProperty().get();
            return n > 0 ? "Bildirimler (" + n + ")" : "Bildirimler";
        }, UiState.unreadCountProperty()));

        UiState.refreshUnreadCount();
        unreadPoller = new Timeline(new KeyFrame(UNREAD_REFRESH_INTERVAL, e -> UiState.refreshUnreadCount()));
        unreadPoller.setCycleCount(Animation.INDEFINITE);
        unreadPoller.play();
    }

    /**
     * Menüdeki ilgili butonu seçili yaparak bir görünümü açar (ör. özet ekrandaki "Tümünü gör").
     * Butonun FXML'deki userData değeri görünüm dosyasının adıdır.
     */
    public static void openView(String fxml) {
        HomeController home = current;
        if (home == null) return;
        home.menuGroup.getToggles().stream()
                .filter(t -> fxml.equals(t.getUserData()))
                .findFirst()
                .ifPresent(t -> t.setSelected(true));
        home.showView(fxml);
    }

    /** Menü butonunu seçili yapar ve ilgili görünümü açar. */
    protected void select(ToggleButton button, String fxml) {
        button.setSelected(true);
        showView(fxml);
    }

    protected void showView(String fxml) {
        try {
            contentArea.getChildren().setAll(SceneNavigator.loadView(fxml));
        } catch (RuntimeException e) {
            Dialogs.error(e);
        }
    }

    /** Ortak "Profilim" ekranı (öğrenci ve personel). */
    @FXML
    protected void onShowProfile() {
        showView("profile-view.fxml");
    }

    @FXML
    protected void onShowNotifications() {
        showView("notifications-view.fxml");
    }

    /** Oturumdaki kullanıcının kendi şifresini değiştirme formu (öğrenci ve personel). */
    @FXML
    protected void onChangePassword() {
        FormDialog form = new FormDialog(contentArea, "Şifre Değiştir");
        PasswordField current = form.add("Mevcut şifre:", new PasswordField());
        PasswordField newPassword = form.add("Yeni şifre:", new PasswordField());
        PasswordField again = form.add("Yeni şifre (tekrar):", new PasswordField());
        form.addNote(PasswordPolicy.description() + " Şifre değişince size bir bildirim gönderilir.");

        boolean saved = form.showAndSave(() -> new AuthService()
                .changePassword(current.getText(), newPassword.getText(), again.getText()));
        if (saved) {
            Dialogs.info("Şifreniz değiştirildi. Bir sonraki girişte yeni şifrenizi kullanın.");
            UiState.refreshUnreadCount();
        }
    }

    @FXML
    protected void onLogout() {
        if (unreadPoller != null) {
            unreadPoller.stop();
        }
        UiState.reset();
        current = null;
        new AuthService().logout();
        SceneNavigator.showLogin();
    }
}
