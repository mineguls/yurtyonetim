package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.User;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Factory Method deseni: kullanıcı nesnesi üretiminin soyut yaratıcısı (Creator).
 * <p>
 * Hangi somut {@link User} sınıfının üretileceğine alt sınıflar ({@link StudentFactory},
 * {@link StaffFactory}) {@link #createUser()} metodunu uygulayarak karar verir. Ortak üretim
 * akışı ({@link #newUser()}) bu sınıftadır: üretilen nesnenin rolünü doğrular ve varsayılanları uygular.
 * <p>
 * Rol → fabrika eşlemesi bir kayıt tablosunda ({@link EnumMap}) tutulur; yeni bir kullanıcı türü
 * eklemek için yeni bir alt sınıf yazıp {@link #register} ile kaydetmek yeterlidir, mevcut kod
 * (if/switch) değişmez.
 */
public abstract class UserFactory {

    private static final Map<Role, UserFactory> REGISTRY = new EnumMap<>(Role.class);

    static {
        register(new StudentFactory());
        register(new StaffFactory());
    }

    /** Factory Method: alt sınıf hangi somut kullanıcı nesnesinin oluşturulacağını belirler. */
    protected abstract User createUser();

    /** Bu fabrikanın ürettiği kullanıcıların rolü. */
    public abstract Role getRole();

    /** Ortak üretim akışı (Template): nesneyi alt sınıfa ürettirir, doğrular ve varsayılanları uygular. */
    public final User newUser() {
        User user = createUser();
        if (user == null || user.getRole() != getRole()) {
            throw new IllegalStateException(getClass().getSimpleName() + " beklenen rolde (" + getRole()
                    + ") kullanıcı üretmedi.");
        }
        user.setActive(true);
        return user;
    }

    // ------------------------------------------------------------------
    // Kayıt tablosu
    // ------------------------------------------------------------------

    /** Fabrikayı rolüyle kaydeder (aynı role yeni fabrika verilirse eskisinin yerini alır). */
    public static void register(UserFactory factory) {
        REGISTRY.put(factory.getRole(), factory);
    }

    /** Kayıtlı fabrikalar (salt okunur). */
    public static Map<Role, UserFactory> registeredFactories() {
        return Collections.unmodifiableMap(REGISTRY);
    }

    /** Role ait fabrikayı döndürür. */
    public static UserFactory forRole(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Rol boş olamaz.");
        }
        UserFactory factory = REGISTRY.get(role);
        if (factory == null) {
            throw new IllegalArgumentException("Bu rol için kayıtlı fabrika yok: " + role);
        }
        return factory;
    }

    // ------------------------------------------------------------------
    // Kısayollar (servis ve DAO katmanı bunları kullanır)
    // ------------------------------------------------------------------

    /** Verilen role ait boş bir kullanıcı nesnesi üretir. */
    public static User create(Role role) {
        return forRole(role).newUser();
    }

    /** Veritabanından gelen rol koduna ("STUDENT", "STAFF") göre kullanıcı üretir. */
    public static User create(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            throw new IllegalArgumentException("Rol kodu boş olamaz.");
        }
        Role role;
        try {
            role = Role.valueOf(roleCode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Bilinmeyen rol kodu: " + roleCode, e);
        }
        return create(role);
    }
}
