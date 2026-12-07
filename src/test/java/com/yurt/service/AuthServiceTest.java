package com.yurt.service;

import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;
import com.yurt.security.AuthenticationException;
import com.yurt.security.Session;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Giriş (AuthService)")
class AuthServiceTest extends DatabaseTest {

    @Test
    @DisplayName("Rolüne göre doğru kullanıcı türü döner ve oturum açılır")
    void loginReturnsRoleSpecificUser() throws Exception {
        User staff = auth.login("personel", "personel123");
        assertInstanceOf(Staff.class, staff);
        assertEquals("P-0001", ((Staff) staff).getEmployeeNo());
        assertSame(staff, Session.getInstance().getCurrentUser().orElseThrow());

        auth.logout();
        assertFalse(Session.getInstance().isLoggedIn());

        User student = auth.login("ogrenci1", "ogrenci123");
        assertInstanceOf(Student.class, student);
        assertEquals("2023001", ((Student) student).getStudentNo());
    }

    @Test
    @DisplayName("Yanlış şifre ve olmayan kullanıcı aynı mesajı verir")
    void wrongCredentials() {
        AuthenticationException wrongPassword =
                assertThrows(AuthenticationException.class, () -> auth.login("personel", "yanlis"));
        AuthenticationException unknownUser =
                assertThrows(AuthenticationException.class, () -> auth.login("olmayan", "personel123"));
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
        assertFalse(Session.getInstance().isLoggedIn());
    }

    @Test
    @DisplayName("Boş kullanıcı adı veya şifre reddedilir")
    void emptyInput() {
        assertThrows(AuthenticationException.class, () -> auth.login(" ", "x"));
        assertThrows(AuthenticationException.class, () -> auth.login("personel", ""));
    }

    @Test
    @DisplayName("Öğrenci kendi şifresini değiştirir: eski şifre geçersiz olur, bildirim gelir")
    void changeOwnPassword() throws Exception {
        loginAsStudent("ogrenci1");
        auth.changePassword("ogrenci123", "yeniSifre1", "yeniSifre1");
        auth.logout();

        assertThrows(AuthenticationException.class, () -> auth.login("ogrenci1", "ogrenci123"));
        auth.login("ogrenci1", "yeniSifre1");
        assertEquals("Şifreniz değiştirildi",
                new NotificationService().getMyNotifications().getFirst().getTitle());
    }

    @Test
    @DisplayName("Personel de kendi şifresini değiştirebilir")
    void staffChangesOwnPassword() throws Exception {
        loginAsStaff();
        auth.changePassword("personel123", "Personel2026", "Personel2026");
        auth.logout();
        assertInstanceOf(Staff.class, auth.login("personel", "Personel2026"));
    }

    @Test
    @DisplayName("Şifre değiştirme kuralları: yanlış mevcut şifre, uyuşmayan tekrar, kısa ve aynı şifre")
    void changePasswordRules() throws Exception {
        loginAsStudent("ogrenci1");
        BusinessRuleException wrong = assertThrows(BusinessRuleException.class,
                () -> auth.changePassword("yanlis", "yeniSifre1", "yeniSifre1"));
        assertEquals("Mevcut şifreniz hatalı.", wrong.getMessage());
        assertThrows(BusinessRuleException.class, () -> auth.changePassword("", "yeniSifre1", "yeniSifre1"));
        assertThrows(BusinessRuleException.class, () -> auth.changePassword("ogrenci123", "yeniSifre1", "yeniSifre2"));
        assertThrows(BusinessRuleException.class, () -> auth.changePassword("ogrenci123", "123", "123"));
        assertThrows(BusinessRuleException.class, () -> auth.changePassword("ogrenci123", "ogrenci123", "ogrenci123"));

        // Hiçbiri şifreyi değiştirmemiş olmalı
        auth.logout();
        assertDoesNotThrow(() -> auth.login("ogrenci1", "ogrenci123"));
    }

    @Test
    @DisplayName("Oturum açmadan şifre değiştirilemez")
    void changePasswordRequiresLogin() {
        assertThrows(IllegalStateException.class, () -> auth.changePassword("ogrenci123", "yeniSifre1", "yeniSifre1"));
    }

    @Test
    @DisplayName("Pasif hesap giriş yapamaz")
    void inactiveAccount() {
        loginAsStaff();
        new StudentService().setActive(STUDENT_CAN, false);
        auth.logout();

        AuthenticationException e =
                assertThrows(AuthenticationException.class, () -> auth.login("ogrenci4", "ogrenci123"));
        assertTrue(e.getMessage().contains("pasif"), e.getMessage());
    }

    @Test
    @DisplayName("Strategy: e-posta (büyük/küçük harf duyarsız) ve öğrenci numarasıyla giriş yapılabilir")
    void loginWithEmailOrStudentNo() throws Exception {
        User byEmail = auth.login("Zeynep.Kaya@ogr.edu.tr", "ogrenci123");
        assertEquals("ogrenci1", byEmail.getUsername());
        auth.logout();

        User byStudentNo = auth.login("2023001", "ogrenci123");
        assertEquals("ogrenci1", byStudentNo.getUsername());
        auth.logout();

        User staffByEmail = auth.login("ayse.yilmaz@yurt.edu.tr", "personel123");
        assertInstanceOf(Staff.class, staffByEmail);
        auth.logout();

        assertThrows(AuthenticationException.class, () -> auth.login("9999999", "ogrenci123"));
        assertThrows(AuthenticationException.class, () -> auth.login("2023001", "yanlis"));
    }
}
