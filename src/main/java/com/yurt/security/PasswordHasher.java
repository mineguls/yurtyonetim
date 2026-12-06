package com.yurt.security;

import org.mindrot.jbcrypt.BCrypt;

/** BCrypt ile şifre hash'leme ve doğrulama işlemleri. */
public final class PasswordHasher {

    /** BCrypt maliyet faktörü (2^12 tur). Yükseldikçe güvenlik artar, hız düşer. */
    private static final int COST = 12;

    private PasswordHasher() {
    }

    /** Düz metin şifreden BCrypt hash üretir. */
    public static String hash(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Şifre boş olamaz.");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(COST));
    }

    /** Düz metin şifrenin hash ile eşleşip eşleşmediğini kontrol eder. */
    public static boolean verify(String plainPassword, String hash) {
        if (plainPassword == null || hash == null || !hash.startsWith("$2")) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, hash);
        } catch (IllegalArgumentException e) {
            return false; // Bozuk hash formatı
        }
    }

    /** Konsoldan hash üretmek için yardımcı: seed verisi hazırlarken kullanılabilir. */
    public static void main(String[] args) {
        for (String arg : args) {
            System.out.println(arg + " -> " + hash(arg));
        }
    }
}
