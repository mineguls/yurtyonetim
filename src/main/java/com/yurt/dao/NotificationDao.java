package com.yurt.dao;

import com.yurt.model.Notification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Bildirimler için DAO. */
public class NotificationDao extends BaseDao<Notification> {

    private static final String SELECT_BASE =
            "SELECT id, user_id, title, message, is_read, created_at FROM notifications";

    /** Bir kullanıcı için listelenecek en fazla bildirim sayısı. */
    private static final int LIST_LIMIT = 200;

    @Override
    public Optional<Notification> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE id = ?", id);
    }

    @Override
    public List<Notification> findAll() {
        return queryList(SELECT_BASE + " ORDER BY created_at DESC, id DESC");
    }

    /** Kullanıcının bildirimleri (yeniden eskiye). */
    public List<Notification> findByUser(int userId) {
        return queryList(SELECT_BASE + " WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT " + LIST_LIMIT, userId);
    }

    public int countUnread(int userId) {
        return queryInt("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE", userId);
    }

    /** Bildirimi okundu yapar; userId kontrolü başkasının bildiriminin değiştirilmesini engeller. */
    public boolean markRead(int notificationId, int userId) {
        return executeUpdate("UPDATE notifications SET is_read = TRUE WHERE id = ? AND user_id = ?",
                notificationId, userId) > 0;
    }

    public int markAllRead(int userId) {
        return executeUpdate("UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE", userId);
    }

    /** Bildirimi siler; userId kontrolü başkasının bildiriminin silinmesini engeller. */
    public boolean deleteOwn(int notificationId, int userId) {
        return executeUpdate("DELETE FROM notifications WHERE id = ? AND user_id = ?", notificationId, userId) > 0;
    }

    public int deleteReadByUser(int userId) {
        return executeUpdate("DELETE FROM notifications WHERE user_id = ? AND is_read = TRUE", userId);
    }

    @Override
    public Notification insert(Notification n) {
        int id = executeInsert("INSERT INTO notifications (user_id, title, message, is_read) VALUES (?, ?, ?, ?)",
                n.getUserId(), n.getTitle(), n.getMessage(), n.isRead());
        n.setId(id);
        return n;
    }

    @Override
    public boolean update(Notification n) {
        return executeUpdate("UPDATE notifications SET title = ?, message = ?, is_read = ? WHERE id = ?",
                n.getTitle(), n.getMessage(), n.isRead(), n.getId()) > 0;
    }

    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM notifications WHERE id = ?", id) > 0;
    }

    @Override
    protected Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getInt("id"));
        n.setUserId(rs.getInt("user_id"));
        n.setTitle(rs.getString("title"));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        n.setCreatedAt(getLocalDateTime(rs, "created_at"));
        return n;
    }
}
