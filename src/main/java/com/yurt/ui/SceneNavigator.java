package com.yurt.ui;

import com.yurt.model.User;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

/** Ekranlar (FXML) arası geçişi tek noktadan yöneten yardımcı sınıf. */
public final class SceneNavigator {

    private static final String FXML_BASE = "/com/yurt/ui/";
    private static final String STYLESHEET = FXML_BASE + "styles.css";

    private static Stage primaryStage;

    private SceneNavigator() {
    }

    /** Uygulama başlarken ana pencere ile bir kez çağrılır. */
    public static void init(Stage stage) {
        primaryStage = Objects.requireNonNull(stage);
    }

    public static void showLogin() {
        show("login.fxml", "Giriş", 480, 420);
    }

    /** Kullanıcının rolüne uygun ana ekranı açar. */
    public static void showHomeFor(User user) {
        switch (user.getRole()) {
            case STUDENT -> show("student-home.fxml", "Öğrenci Paneli", 900, 600);
            case STAFF -> show("staff-home.fxml", "Personel Paneli", 1000, 650);
        }
    }

    /** Ana ekranın içerik alanına yerleştirilecek bir görünümü (FXML) yükler. */
    public static Parent loadView(String fxml) {
        URL location = SceneNavigator.class.getResource(FXML_BASE + fxml);
        if (location == null) {
            throw new IllegalStateException("FXML bulunamadı: " + fxml);
        }
        try {
            return FXMLLoader.load(location);
        } catch (IOException e) {
            throw new IllegalStateException("Görünüm yüklenemedi: " + fxml, e);
        }
    }

    private static void show(String fxml, String title, double width, double height) {
        if (primaryStage == null) {
            throw new IllegalStateException("SceneNavigator.init() çağrılmadı.");
        }
        URL location = SceneNavigator.class.getResource(FXML_BASE + fxml);
        if (location == null) {
            throw new IllegalStateException("FXML bulunamadı: " + fxml);
        }
        try {
            Parent root = FXMLLoader.load(location);
            Scene scene = new Scene(root, width, height);
            URL css = SceneNavigator.class.getResource(STYLESHEET);
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }
            primaryStage.setScene(scene);
            primaryStage.setTitle("Yurt Yönetim Sistemi - " + title);
            primaryStage.centerOnScreen();
        } catch (IOException e) {
            throw new IllegalStateException("Ekran yüklenemedi: " + fxml, e);
        }
    }
}
