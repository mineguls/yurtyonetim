package com.yurt.service;

import com.yurt.dao.NotificationDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.model.Notification;
import com.yurt.model.User;
import com.yurt.security.AuthenticationException;
import com.yurt.security.PasswordHasher;
import com.yurt.security.Session;
import com.yurt.security.lookup.EmailLookupStrategy;
import com.yurt.security.lookup.StudentNoLookupStrategy;
import com.yurt.security.lookup.UserLookupStrategy;
import com.yurt.security.lookup.UsernameLookupStrategy;

import java.util.List;
import java.util.Optional;

/**
 * Giriş / çıkış ve kullanıcının kendi şifresini değiştirmesi.
 * <p>
 * Giriş tanımlayıcısı (kullanıcı adı, e-posta veya öğrenci no) Strategy deseniyle çözülür:
 * {@link UserLookupStrategy} listesindeki stratejilerden tanımlayıcıyı destekleyenler sırayla denenir.
 */
public class AuthService {

    private final UserDao userDao;
    private final NotificationDao notificationDao;
    private final List<UserLookupStrategy> lookupStrategies;

    public AuthService() {
        this(new UserDao(), new NotificationDao());
    }

    public AuthService(UserDao userDao, NotificationDao notificationDao) {
        this(userDao, notificationDao, List.of(
                new StudentNoLookupStrategy(userDao),
                new EmailLookupStrategy(userDao),
                new UsernameLookupStrategy(userDao)));
    }

    /** Stratejiler verilen sırayla denenir (daha özel olanlar önce). */
    public AuthService(UserDao userDao, NotificationDao notificationDao, List<UserLookupStrategy> lookupStrategies) {
        this.userDao = userDao;
        this.notificationDao = notificationDao;
        this.lookupStrategies = List.copyOf(lookupStrategies);
    }

    /**
     * Tanımlayıcı (kullanıcı adı, e-posta veya öğrenci no) ve şifreyi doğrular; başarılıysa oturumu başlatır.
     */
    public User login(String identifier, String password) throws AuthenticationException {
        if (identifier == null || identifier.isBlank() || password == null || password.isEmpty()) {
            throw new AuthenticationException("Kullanıcı adı / e-posta / öğrenci no ve şifre boş bırakılamaz.");
        }
        Optional<User> found = findUser(identifier.trim());

        // Kullanıcı yok ya da şifre yanlışsa aynı mesaj verilir (kullanıcı adı tahminini zorlaştırır)
        if (found.isEmpty() || !PasswordHasher.verify(password, found.get().getPasswordHash())) {
            throw new AuthenticationException("Giriş bilgileri veya şifre hatalı.");
        }
        User user = found.get();
        if (!user.isActive()) {
            throw new AuthenticationException("Hesabınız pasif durumda. Lütfen yurt yönetimiyle iletişime geçin.");
        }
        Session.getInstance().login(user);
        return user;
    }

    /** Tanımlayıcıyı destekleyen stratejileri sırayla dener; ilk bulunan kullanıcıyı döndürür. */
    private Optional<User> findUser(String identifier) {
        for (UserLookupStrategy strategy : lookupStrategies) {
            if (strategy.supports(identifier)) {
                Optional<User> user = strategy.find(identifier);
                if (user.isPresent()) {
                    return user;
                }
            }
        }
        return Optional.empty();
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
