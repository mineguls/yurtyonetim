package com.yurt.service;

import com.yurt.model.Staff;
import com.yurt.service.StaffService.StaffData;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Personel yönetimi (StaffService)")
class StaffServiceTest extends DatabaseTest {

    /** Örnek verideki tek personel (personel / personel123). */
    private static final int SEED_STAFF = 1;

    private final StaffService service = new StaffService();

    private static StaffData data(String username, String email, String employeeNo) {
        return new StaffData(username, "Ali", "Kurt", email, "0555 000 11 22", null, employeeNo, "Yurt Görevlisi", 2);
    }

    @BeforeEach
    void login() {
        loginAsStaff();
    }

    @Test
    @DisplayName("Ekleme, listeleme, güncelleme ve silme (CRUD)")
    void crud() {
        Staff created = service.create(data("ali.kurt", "Ali.Kurt@yurt.edu.tr", "P-0002"), "sifre123");
        assertEquals("ali.kurt@yurt.edu.tr", created.getEmail());
        assertEquals(2, service.getAll().size());

        service.update(created.getId(), new StaffData("ali.kurt", "Ali", "Kurt", "ali.kurt@yurt.edu.tr", null,
                "Merkez Mah. No:1", "P-0002", "Müdür Yardımcısı", null));
        Staff updated = service.getAll().stream().filter(s -> s.getId().equals(created.getId())).findFirst().orElseThrow();
        assertEquals("Müdür Yardımcısı", updated.getTitle());
        assertNull(updated.getDormitoryId());
        assertEquals("Merkez Mah. No:1", updated.getAddress());

        loginAs("ali.kurt", "sifre123"); // yeni personel giriş yapabilir
        service.delete(SEED_STAFF);      // başka personeli silebilir
        assertEquals(1, service.getAll().size());
    }

    @Test
    @DisplayName("Sicil no, kullanıcı adı ve e-posta benzersizdir; bilinmeyen bina reddedilir")
    void uniqueAndValid() {
        assertThrows(BusinessRuleException.class, () -> service.create(data("ali.kurt", "ali@yurt.edu.tr", "P-0001"), "sifre123"));
        assertThrows(BusinessRuleException.class, () -> service.create(data("personel", "ali@yurt.edu.tr", "P-0002"), "sifre123"));
        assertThrows(BusinessRuleException.class, () -> service.create(data("ali.kurt", "ayse.yilmaz@yurt.edu.tr", "P-0002"), "sifre123"));
        assertThrows(BusinessRuleException.class, () -> service.create(new StaffData("ali.kurt", "Ali", "Kurt",
                "ali@yurt.edu.tr", null, null, "P-0002", "Görevli", 999), "sifre123"));
    }

    @Test
    @DisplayName("Personel kendi hesabını silemez/pasifleştiremez; son aktif personel korunur")
    void selfAndLastActive() {
        assertThrows(BusinessRuleException.class, () -> service.delete(SEED_STAFF));
        assertThrows(BusinessRuleException.class, () -> service.setActive(SEED_STAFF, false));

        Staff other = service.create(data("ali.kurt", "ali@yurt.edu.tr", "P-0002"), "sifre123");
        service.setActive(other.getId(), false);
        loginAs("personel", "personel123");
        service.setActive(other.getId(), true);
    }

    @Test
    @DisplayName("Öğrenci personel işlemlerini yapamaz")
    void studentCannotManageStaff() {
        loginAsStudent("ogrenci1");
        assertThrows(BusinessRuleException.class, service::getAll);
        assertThrows(BusinessRuleException.class, () -> service.delete(SEED_STAFF));
    }
}
