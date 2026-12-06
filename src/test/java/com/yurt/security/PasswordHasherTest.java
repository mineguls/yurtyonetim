package com.yurt.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** BCrypt ile şifre saklama. */
@DisplayName("PasswordHasher (BCrypt)")
class PasswordHasherTest {

    @Test
    @DisplayName("Şifre düz metin saklanmaz ve doğrulanabilir")
    void hashAndVerify() {
        String hash = PasswordHasher.hash("gizli123");
        assertNotEquals("gizli123", hash);
        assertTrue(hash.startsWith("$2a$12$"), "BCrypt, maliyet 12 beklenir: " + hash);
        assertTrue(PasswordHasher.verify("gizli123", hash));
        assertFalse(PasswordHasher.verify("Gizli123", hash));
    }

    @Test
    @DisplayName("Aynı şifrenin her hash'i farklıdır (rastgele salt)")
    void saltIsRandom() {
        assertNotEquals(PasswordHasher.hash("gizli123"), PasswordHasher.hash("gizli123"));
    }

    @Test
    @DisplayName("Örnek verideki hash'ler örnek şifrelerle eşleşir")
    void seedHashes() {
        // db/seed.sql'deki personel ve öğrenci şifrelerinin hash'i doğru mu?
        String seed = readSeed();
        assertTrue(seedHashMatches(seed, "personel123"));
        assertTrue(seedHashMatches(seed, "ogrenci123"));
    }

    @Test
    @DisplayName("Boş veya bozuk hash ile doğrulama başarısız olur (hata fırlatmaz)")
    void invalidHash() {
        assertFalse(PasswordHasher.verify("x", null));
        assertFalse(PasswordHasher.verify("x", "bozuk-hash"));
    }

    private static String readSeed() {
        try {
            return java.nio.file.Files.readString(java.nio.file.Path.of("db/seed.sql"));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean seedHashMatches(String seed, String password) {
        var m = java.util.regex.Pattern.compile("\\$2a\\$\\d{2}\\$[./A-Za-z0-9]{53}").matcher(seed);
        while (m.find()) {
            if (PasswordHasher.verify(password, m.group())) return true;
        }
        return false;
    }
}
