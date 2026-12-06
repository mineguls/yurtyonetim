package com.yurt.support;

import com.yurt.config.DatabaseConnection;
import com.yurt.security.AuthenticationException;
import com.yurt.service.AuthService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;

/**
 * Veritabanı kullanan testlerin ortak üst sınıfı.
 * <p>
 * Her testten önce test veritabanı örnek veriyle sıfırdan kurulur ve oturum kapatılır;
 * böylece testler birbirinden bağımsızdır ve hangi sırayla çalıştıkları önemli değildir.
 * <p>
 * Örnek veri (db/seed.sql): 1 personel, 4 öğrenci, 2 bina, 6 oda.
 * Zeynep (id 2) ve Elif (id 3) Lale 101'de (oda 1, dolu); Mehmet (id 4) Çınar 101'de (oda 4);
 * Can (id 5) yerleşimsiz. Oda 6 bakımda. İzin #1 Zeynep'in bekleyen talebi, #2 Mehmet'in geçmiş onaylı izni.
 */
public abstract class DatabaseTest {

    protected static final int ROOM_LALE_101 = 1;
    protected static final int ROOM_LALE_102 = 2;
    protected static final int ROOM_LALE_201 = 3;
    protected static final int ROOM_CINAR_101 = 4;
    protected static final int ROOM_CINAR_102 = 5;
    protected static final int ROOM_CINAR_201_MAINTENANCE = 6;

    protected static final int STUDENT_ZEYNEP = 2;
    protected static final int STUDENT_ELIF = 3;
    protected static final int STUDENT_MEHMET = 4;
    protected static final int STUDENT_CAN = 5;

    protected final AuthService auth = new AuthService();

    @BeforeEach
    void prepareDatabase() {
        Assumptions.assumeTrue(TestDatabase.isConfigured(),
                "config.test.properties bulunamadı; veritabanı testleri atlandı "
                        + "(config.test.properties.example dosyasına bakın).");
        auth.logout();
        TestDatabase.reset();
    }

    @AfterAll
    static void closeConnection() {
        if (TestDatabase.isConfigured()) {
            DatabaseConnection.getInstance().close();
        }
    }

    protected void loginAsStaff() {
        loginAs("personel", "personel123");
    }

    /** Örnek verideki öğrenciler: ogrenci1 (Zeynep), ogrenci2 (Elif), ogrenci3 (Mehmet), ogrenci4 (Can). */
    protected void loginAsStudent(String username) {
        loginAs(username, "ogrenci123");
    }

    protected void loginAs(String username, String password) {
        auth.logout();
        try {
            auth.login(username, password);
        } catch (AuthenticationException e) {
            throw new IllegalStateException("Test girişi başarısız: " + username, e);
        }
    }
}
