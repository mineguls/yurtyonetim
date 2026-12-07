package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.UserDao;
import com.yurt.model.User;
import com.yurt.security.Session;

import java.util.Map;

/**
 * Oturumdaki kullanıcının kendi profili.
 * <p>
 * Kullanıcı yalnızca iletişim bilgilerini (e-posta, telefon, adres) değiştirebilir.
 * Ad, soyad, öğrenci no, bölüm gibi resmi bilgiler yalnızca personel tarafından değiştirilir.
 */
public class ProfileService {

    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_users_email", "Bu e-posta adresi başka bir kullanıcıya ait.");

    private final UserDao userDao;

    public ProfileService() {
        this(new UserDao());
    }

    public ProfileService(UserDao userDao) {
        this.userDao = userDao;
    }

    /** Oturumdaki kullanıcının veritabanındaki güncel bilgileri. */
    public User getMyProfile() {
        int id = Session.getInstance().requireUser().getId();
        return userDao.findById(id).orElseThrow(() -> new BusinessRuleException("Kullanıcı bulunamadı."));
    }

    /** İletişim bilgilerini günceller ve oturumdaki kullanıcı nesnesini de yeniler. */
    public User updateMyContact(String email, String phone, String address) {
        User me = Session.getInstance().requireUser();
        AccountRules.validate(email, phone, address);
        String normalizedEmail = AccountRules.email(email);
        String normalizedPhone = AccountRules.optional(phone);
        String normalizedAddress = AccountRules.optional(address);
        try {
            userDao.updateContact(me.getId(), normalizedEmail, normalizedPhone, normalizedAddress);
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
        me.setEmail(normalizedEmail);
        me.setPhone(normalizedPhone);
        me.setAddress(normalizedAddress);
        return me;
    }
}
