package com.yurt.service;

/**
 * Şifre kuralları. Yeni öğrenci kaydı, personelin şifre sıfırlaması ve kullanıcının kendi
 * şifresini değiştirmesi aynı kuralları kullanır.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 6;
    /** BCrypt yalnızca ilk 72 baytı dikkate alır; daha uzun şifreler sessizce kısaltılmasın diye reddedilir. */
    public static final int MAX_LENGTH = 72;

    private PasswordPolicy() {
    }

    /** Kurallara uymayan şifre için {@link BusinessRuleException} fırlatır. */
    public static void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new BusinessRuleException("Şifre en az " + MIN_LENGTH + " karakter olmalıdır.");
        }
        if (password.length() > MAX_LENGTH) {
            throw new BusinessRuleException("Şifre en fazla " + MAX_LENGTH + " karakter olabilir.");
        }
        if (password.isBlank()) {
            throw new BusinessRuleException("Şifre yalnızca boşluktan oluşamaz.");
        }
    }

    /** Formlarda gösterilecek kısa açıklama. */
    public static String description() {
        return "En az " + MIN_LENGTH + ", en fazla " + MAX_LENGTH + " karakter.";
    }
}
