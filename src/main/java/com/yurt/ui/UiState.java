package com.yurt.ui;

import com.yurt.service.NotificationService;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

/** Arayüz genelinde paylaşılan durum: okunmamış bildirim sayısı. */
public final class UiState {

    private static final IntegerProperty UNREAD_COUNT = new SimpleIntegerProperty(0);
    private static final NotificationService NOTIFICATION_SERVICE = new NotificationService();

    private UiState() {
    }

    public static ReadOnlyIntegerProperty unreadCountProperty() {
        return UNREAD_COUNT;
    }

    /** Okunmamış bildirim sayısını veritabanından yeniden okur (arka planda). */
    public static void refreshUnreadCount() {
        UiTasks.run(NOTIFICATION_SERVICE::countMyUnread, UNREAD_COUNT::set,
                ex -> System.err.println("Bildirim sayısı alınamadı: " + ex.getMessage()));
    }

    /** Çıkışta sıfırlanır. */
    public static void reset() {
        UNREAD_COUNT.set(0);
    }
}
