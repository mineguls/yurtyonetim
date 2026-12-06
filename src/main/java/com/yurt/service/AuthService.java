package com.yurt.service;

import com.yurt.dao.NotificationDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.model.Notification;
import com.yurt.model.User;
import com.yurt.security.AuthenticationException;
import com.yurt.security.PasswordHasher;
import com.yurt.security.Session;

import java.util.Optional;

/** Giriş / çıkış ve kullanıcının kendi şifresini değiştirmesi. */
public class AuthService {

    private final UserDao userDao;
    private final NotificationDao notificationDao;

    public AuthService() {
        this(new UserDao(), new NotificationDao());
    }

    public AuthService(UserDao userDao, NotificationDao notificationDao) {
        this.userDao = userDao;
        this.notificationDao = notificationDao;
    }

    /** Kullanıcı adı ve şifreyi doğrular; başarılıysa oturumu başlatır. */
    public User login(String username, String password) throws AuthenticationException {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AuthenticationException("Kullanıcı adı ve şifre boş bırakılamaz.");
        }
        Optional<User> found = userDao.findByUsername(username.trim());

        // Kullanıcı yok ya da şifre yanlışsa aynı mesaj verilir (kullanıcı adı tahminini zorlaştırır)
        if (found.isEmpty() || !PasswordHasher.verify(password, found.get().getPasswordHash())) {
            throw new AuthenticationException("Kullanıcı adı veya şifre hatalı.");
        }
        User user = found.get();
        if (!user.isActive()) {
            throw new AuthenticationException("Hesabınız pasif durumda. Lütfen yurt yönetimiyle iletişime geçin.");
        }
        Session.getInstance().login(user);
        return user;
    }

    public void logout() {
        Session.getInstance().logout();
    }

    /**
     * Oturumdaki kullanıcının kendi şifresini değiştirir (öğrenci ve personel).
     * Mevcut şifre doğrulanır; yeni şifre iki kez aynı girilmeli, kurallara uymalı ve eskisinden farklı olmalıdır.
     * Kullanıcıya "şifreniz değiştirildi" bildirimi gönderilir (aynı transaction içinde).
     */
    public void changePassword(String currentPassword, String newPassword, String newPasswordAgain) {
        User sessionUser = Session.getInstance().requireUser();
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new BusinessRuleException("Mevcut şifrenizi girin.");
        }
        PasswordPolicy.validate(newPassword);
        if (!newPassword.equals(newPasswordAgain)) {
            throw new BusinessRuleException("Yeni şifre ve tekrarı aynı değil.");
        }
        if (newPassword.equals(currentPassword)) {
            throw new BusinessRuleException("Yeni şifre mevcut şifrenizle aynı olamaz.");
        }

        String newHash = PasswordHasher.hash(newPassword);
        TransactionManager.inTransaction(() -> {
            // Şifre oturumdaki eski kopyaya göre değil, veritabanındaki güncel kayda göre doğrulanır
            User stored = userDao.findById(sessionUser.getId())
                    .orElseThrow(() -> new BusinessRuleException("Kullanıcı bulunamadı."));
            if (!PasswordHasher.verify(currentPassword, stored.getPasswordHash())) {
                throw new BusinessRuleException("Mevcut şifreniz hatalı.");
            }
            userDao.updatePassword(stored.getId(), newHash);
            notificationDao.insert(new Notification(stored.getId(), "Şifreniz değiştirildi",
                    "Hesabınızın şifresi değiştirildi. Bu işlemi siz yapmadıysanız yurt yönetimine başvurun."));
            return null;
        });
        sessionUser.setPasswordHash(newHash);
    }
}
