package com.yurt.service;

import com.yurt.dao.NotificationDao;
import com.yurt.model.Notification;
import com.yurt.security.Session;

import java.util.List;

/** Oturumdaki kullanıcının bildirim işlemleri. */
public class NotificationService {

    private final NotificationDao notificationDao;

    public NotificationService() {
        this(new NotificationDao());
    }

    public NotificationService(NotificationDao notificationDao) {
        this.notificationDao = notificationDao;
    }

    public List<Notification> getMyNotifications() {
        return notificationDao.findByUser(currentUserId());
    }

    public int countMyUnread() {
        return Session.getInstance().isLoggedIn() ? notificationDao.countUnread(currentUserId()) : 0;
    }

    public void markRead(int notificationId) {
        notificationDao.markRead(notificationId, currentUserId());
    }

    public int markAllRead() {
        return notificationDao.markAllRead(currentUserId());
    }

    /** Kullanıcının kendi bildirimini siler. */
    public void delete(int notificationId) {
        notificationDao.deleteOwn(notificationId, currentUserId());
    }

    /** Kullanıcının okunmuş bildirimlerini siler; silinen sayıyı döndürür. */
    public int deleteAllRead() {
        return notificationDao.deleteReadByUser(currentUserId());
    }

    private static int currentUserId() {
        return Session.getInstance().requireUser().getId();
    }
}
