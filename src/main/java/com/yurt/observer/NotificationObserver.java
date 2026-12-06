package com.yurt.observer;

import com.yurt.dao.NotificationDao;
import com.yurt.dao.UserDao;
import com.yurt.model.LeaveRequest;
import com.yurt.model.Notification;
import com.yurt.model.Role;
import com.yurt.model.User;

import java.time.format.DateTimeFormatter;

/**
 * İzin talebi olaylarına karşılık notifications tablosuna bildirim yazan gözlemci.
 * <ul>
 *   <li>Yeni talep / iptal → tüm aktif personele</li>
 *   <li>Onay / ret → talebi yapan öğrenciye</li>
 * </ul>
 * Servis bu gözlemciyi transaction içinde çağırdığı için bildirim yazılamazsa talep işlemi de geri alınır.
 */
public class NotificationObserver implements LeaveRequestObserver {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final NotificationDao notificationDao;
    private final UserDao userDao;

    public NotificationObserver() {
        this(new NotificationDao(), new UserDao());
    }

    public NotificationObserver(NotificationDao notificationDao, UserDao userDao) {
        this.notificationDao = notificationDao;
        this.userDao = userDao;
    }

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        LeaveRequest r = event.request();
        String period = DATE.format(r.getStartDate()) + " - " + DATE.format(r.getEndDate());

        switch (event.type()) {
            case CREATED -> notifyAllStaff("Yeni izin talebi",
                    r.getStudentName() + " (" + r.getStudentNo() + "), " + period
                            + " tarihleri için izin talebinde bulundu (Gidilecek yer: " + r.getDestination() + ").");
            case CANCELLED -> notifyAllStaff("İzin talebi iptal edildi",
                    r.getStudentName() + " (" + r.getStudentNo() + "), " + period
                            + " tarihli izin talebini iptal etti.");
            case APPROVED -> notifyStudent(r, "İzin talebiniz onaylandı",
                    period + " tarihli (" + r.getDestination() + ") izin talebiniz onaylandı."
                            + noteSuffix(r, "Not"));
            case REJECTED -> notifyStudent(r, "İzin talebiniz reddedildi",
                    period + " tarihli (" + r.getDestination() + ") izin talebiniz reddedildi."
                            + noteSuffix(r, "Gerekçe"));
        }
    }

    private void notifyAllStaff(String title, String message) {
        for (User staff : userDao.findActiveByRole(Role.STAFF)) {
            notificationDao.insert(new Notification(staff.getId(), title, message));
        }
    }

    private void notifyStudent(LeaveRequest r, String title, String message) {
        notificationDao.insert(new Notification(r.getStudentId(), title, message));
    }

    private static String noteSuffix(LeaveRequest r, String label) {
        return r.getReviewNote() == null ? "" : " " + label + ": " + r.getReviewNote();
    }
}
