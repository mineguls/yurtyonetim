package com.yurt.app;

import com.yurt.config.DatabaseConnection;
import com.yurt.ui.SceneNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

/** JavaFX uygulamasının giriş sınıfı. */
public class YurtApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Yurt Yönetim Sistemi");
        stage.setMinWidth(480);
        stage.setMinHeight(420);
        SceneNavigator.init(stage);
        SceneNavigator.showLogin();
        stage.show();
    }

    @Override
    public void stop() {
        // Uygulama kapanırken veritabanı bağlantısını serbest bırak
        DatabaseConnection.getInstance().close();
    }
}
