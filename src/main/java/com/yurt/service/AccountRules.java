package com.yurt.service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Hesap ve iletişim bilgisi (kullanıcı adı, e-posta, telefon, adres) doğrulama ve normalleştirme kuralları.
 * Öğrenci kaydı, personel kaydı ve kullanıcının kendi profilini güncellemesi aynı kuralları kullanır.
 */
final class AccountRules {

    static final int MAX_EMAIL = 100;
    static final int MAX_ADDRESS = 255;

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern PHONE = Pattern.compile("[0-9 +()-]{7,20}");

    private AccountRules() {
    }

    static void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new BusinessRuleException("Kullanıcı adı boş bırakılamaz.");
        }
        if (!USERNAME.matcher(username.trim()).matches()) {
            throw new BusinessRuleException("Kullanıcı adı 3-50 karakter olmalı; yalnızca harf, rakam, nokta, alt çizgi ve tire içerebilir (Türkçe karakter kullanılamaz).");
        }
    }

    static void validate(String email, String phone, String address) {
        if (email == null || email.isBlank()) {
            throw new BusinessRuleException("E-posta boş bırakılamaz.");
        }
        if (email.trim().length() > MAX_EMAIL) {
            throw new BusinessRuleException("E-posta en fazla " + MAX_EMAIL + " karakter olabilir.");
        }
        if (!EMAIL.matcher(email.trim()).matches()) {
            throw new BusinessRuleException("Geçerli bir e-posta adresi yazın (örn. ad.soyad@ogr.edu.tr).");
        }
        if (phone != null && !phone.isBlank() && !PHONE.matcher(phone.trim()).matches()) {
            throw new BusinessRuleException("Telefon numarası 7-20 karakter olmalı ve yalnızca rakam, boşluk, +, -, ( ) içermelidir.");
        }
        if (address != null && address.trim().length() > MAX_ADDRESS) {
            throw new BusinessRuleException("Adres en fazla " + MAX_ADDRESS + " karakter olabilir.");
        }
    }

    static String email(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Boş metni null'a çevirir, doluysa kırpar. */
    static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
