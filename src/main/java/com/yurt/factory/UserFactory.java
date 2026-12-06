package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;

/**
 * Factory deseni: Role bilgisine göre uygun {@link User} alt sınıfını üretir.
 * Yeni bir kullanıcı türü eklendiğinde yalnızca bu sınıf ve {@link Role} güncellenir.
 */
public final class UserFactory {

    private UserFactory() {
        // Yardımcı sınıf; örneği oluşturulmaz.
    }

    /** Verilen role ait boş bir kullanıcı nesnesi üretir. */
    public static User create(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Rol boş olamaz.");
        }
        return switch (role) {
            case STUDENT -> new Student();
            case STAFF -> new Staff();
        };
    }

    /** Veritabanından gelen rol koduna ("STUDENT", "STAFF") göre kullanıcı üretir. */
    public static User create(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            throw new IllegalArgumentException("Rol kodu boş olamaz.");
        }
        try {
            return create(Role.valueOf(roleCode.trim().toUpperCase(java.util.Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Bilinmeyen rol kodu: " + roleCode, e);
        }
    }
}
