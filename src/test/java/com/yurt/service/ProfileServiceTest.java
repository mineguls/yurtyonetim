package com.yurt.service;

import com.yurt.model.Student;
import com.yurt.model.User;
import com.yurt.security.Session;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Profilim (ProfileService)")
class ProfileServiceTest extends DatabaseTest {

    private final ProfileService service = new ProfileService();

    @Test
    @DisplayName("Öğrenci profilini görür ve e-posta, telefon, adresini günceller")
    void updateOwnContact() {
        loginAsStudent("ogrenci2");
        Student me = (Student) service.getMyProfile();
        assertEquals("2024017", me.getStudentNo());
        assertNull(me.getAddress());

        service.updateMyContact("Elif.Yeni@ogr.edu.tr", "0533 444 55 66", "  Yeni Mah. No:3, Bursa ");
        User reloaded = service.getMyProfile();
        assertEquals("elif.yeni@ogr.edu.tr", reloaded.getEmail());
        assertEquals("0533 444 55 66", reloaded.getPhone());
        assertEquals("Yeni Mah. No:3, Bursa", reloaded.getAddress());
        assertEquals("elif.yeni@ogr.edu.tr", Session.getInstance().requireUser().getEmail());

        service.updateMyContact("elif.yeni@ogr.edu.tr", " ", "");
        assertNull(service.getMyProfile().getPhone());
        assertNull(service.getMyProfile().getAddress());
    }

    @Test
    @DisplayName("Geçersiz veya başkasına ait e-posta reddedilir")
    void invalid() {
        loginAsStudent("ogrenci2");
        assertThrows(BusinessRuleException.class, () -> service.updateMyContact("gecersiz", null, null));
        assertThrows(BusinessRuleException.class, () -> service.updateMyContact("zeynep.kaya@ogr.edu.tr", null, null));
        assertThrows(BusinessRuleException.class, () -> service.updateMyContact("elif@ogr.edu.tr", "abc", null));
    }

    @Test
    @DisplayName("Oturum açılmadan profil güncellenemez")
    void requiresLogin() {
        assertThrows(IllegalStateException.class, () -> service.updateMyContact("a@b.cc", null, null));
    }
}
