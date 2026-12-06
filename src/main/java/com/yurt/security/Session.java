package com.yurt.security;

import com.yurt.model.Role;
import com.yurt.model.User;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Oturum açmış kullanıcıyı uygulama genelinde tutan Singleton sınıf.
 * Masaüstü uygulamasında aynı anda tek bir oturum bulunur.
 */
public final class Session {

    /** Holder idiom: sınıf ilk kullanıldığında JVM tarafından thread-safe biçimde oluşturulur. */
    private static final class Holder {
        private static final Session INSTANCE = new Session();
    }

    private volatile User currentUser;
    private volatile LocalDateTime loginTime;

    private Session() {
    }

    public static Session getInstance() {
        return Holder.INSTANCE;
    }

    /** Kullanıcıyı oturuma alır. */
    public synchronized void login(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Kullanıcı boş olamaz.");
        }
        this.currentUser = user;
        this.loginTime = LocalDateTime.now();
    }

    /** Oturumu sonlandırır. */
    public synchronized void logout() {
        this.currentUser = null;
        this.loginTime = null;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public Optional<User> getCurrentUser() {
        return Optional.ofNullable(currentUser);
    }

    /** Oturumdaki kullanıcıyı döndürür; oturum yoksa hata fırlatır. */
    public User requireUser() {
        User user = currentUser;
        if (user == null) {
            throw new IllegalStateException("Oturum açmış kullanıcı yok.");
        }
        return user;
    }

    /** Oturumdaki kullanıcının verilen role sahip olup olmadığını kontrol eder. */
    public boolean hasRole(Role role) {
        User user = currentUser;
        return user != null && user.getRole() == role;
    }

    public Optional<LocalDateTime> getLoginTime() {
        return Optional.ofNullable(loginTime);
    }
}
