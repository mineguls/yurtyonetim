package com.yurt.observer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** İzin talebi olaylarını konsola yazan basit gözlemci (izleme / hata ayıklama amaçlı). */
public class LoggingObserver implements LeaveRequestObserver {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        System.out.println("[" + TIME.format(LocalDateTime.now()) + "] İzin talebi #" + event.request().getId()
                + " " + event.type() + " -> durum: " + event.request().getStatus().getDisplayName()
                + " (öğrenci: " + event.request().getStudentName() + ")");
    }
}
