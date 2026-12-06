package com.yurt.app;

import javafx.application.Application;

/**
 * Uygulamanın başlangıç noktası.
 * <p>
 * Application'ı genişletmeyen ayrı bir main sınıfı, modülsüz (module-info olmayan) projelerde
 * IntelliJ'den doğrudan çalıştırırken "JavaFX runtime components are missing" hatasını önler.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(YurtApp.class, args);
    }
}
