package com.yurt.ui;

import javafx.application.Platform;
import javafx.concurrent.Task;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Veritabanı gibi yavaş işlemleri arka plan iş parçacığında çalıştırıp
 * sonucu JavaFX uygulama iş parçacığında işleyen yardımcı sınıf.
 */
public final class UiTasks {

    private UiTasks() {
    }

    /** İşi arka planda çalıştırır; hata olursa kullanıcıya hata penceresi gösterir. */
    public static <T> void run(Callable<T> work, Consumer<T> onSuccess) {
        run(work, onSuccess, Dialogs::error);
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> onError.accept(task.getException()));
        Thread thread = new Thread(task, "arka-plan-islemi");
        thread.setDaemon(true);
        thread.start();
    }

    /** Sonuç döndürmeyen işler için kısayol. */
    public static void runVoid(ThrowingRunnable work, Runnable onSuccess) {
        run(() -> {
            work.run();
            return null;
        }, ignored -> onSuccess.run());
    }

    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    /** JavaFX iş parçacığında değilse oraya aktarır. */
    static void onFx(Runnable r) {
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }
}
