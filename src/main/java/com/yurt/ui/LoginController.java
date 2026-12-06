package com.yurt.ui;

import com.yurt.model.User;
import com.yurt.security.AuthenticationException;
import com.yurt.service.AuthService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;

/** Giriş ekranının (login.fxml) denetleyicisi. */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Label errorLabel;
    @FXML private ProgressIndicator progress;

    private final AuthService authService = new AuthService();

    @FXML
    private void initialize() {
        setBusy(false);
        hideError();
    }

    /** Giriş butonuna basıldığında veya şifre alanında Enter'a basıldığında çalışır. */
    @FXML
    private void onLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();

        // Veritabanı ve BCrypt işlemleri arayüzü dondurmasın diye arka planda çalıştırılır
        Task<User> task = new Task<>() {
            @Override
            protected User call() throws Exception {
                return authService.login(username, password);
            }
        };
        task.setOnSucceeded(e -> SceneNavigator.showHomeFor(task.getValue()));
        task.setOnFailed(e -> {
            setBusy(false);
            passwordField.clear();
            showError(toMessage(task.getException()));
        });

        hideError();
        setBusy(true);
        Thread thread = new Thread(task, "giris-islemi");
        thread.setDaemon(true);
        thread.start();
    }

    private static String toMessage(Throwable ex) {
        if (ex instanceof AuthenticationException) {
            return ex.getMessage();
        }
        if (ex instanceof IllegalStateException) {
            return ex.getMessage(); // Örn. config.properties eksik
        }
        ex.printStackTrace();
        return "Veritabanına bağlanılamadı. Lütfen ayarları kontrol edin.";
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        usernameField.setDisable(busy);
        passwordField.setDisable(busy);
        progress.setVisible(busy);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}
