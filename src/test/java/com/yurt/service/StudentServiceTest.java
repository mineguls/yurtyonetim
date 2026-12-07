package com.yurt.service;

import com.yurt.model.Gender;
import com.yurt.model.Student;
import com.yurt.security.AuthenticationException;
import com.yurt.service.StudentService.StudentData;
import com.yurt.service.StudentService.StudentSummary;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Öğrenci yönetimi (StudentService)")
class StudentServiceTest extends DatabaseTest {

    private final StudentService service = new StudentService();

    private static StudentData data(String username, String email, String studentNo) {
        return new StudentData(username, "Ayşe", "Çelik", email, "0532 111 22 33", studentNo,
                "Kimya", 2, Gender.FEMALE, LocalDate.of(2005, 4, 1));
    }

    @BeforeEach
    void login() {
        loginAsStaff();
    }

    @Test
    @DisplayName("Yeni öğrenci kaydedilir; e-posta küçük harfe çevrilir; listede yerleşimsiz görünür")
    void create() {
        Student s = service.create(data("ayse.celik", "Ayse.Celik@ogr.edu.tr", "9001"), "sifre123");
        assertNotNull(s.getId());
        assertEquals("ayse.celik@ogr.edu.tr", s.getEmail());

        StudentSummary summary = service.getStudents().stream()
                .filter(x -> x.student().getId().equals(s.getId())).findFirst().orElseThrow();
        assertFalse(summary.isPlaced());
    }

    @Test
    @DisplayName("Kullanıcı adı, e-posta ve öğrenci numarası benzersizdir")
    void uniqueFields() {
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("ogrenci1", "yeni@ogr.edu.tr", "9001"), "sifre123"));
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("ayse.celik", "zeynep.kaya@ogr.edu.tr", "9001"), "sifre123"));
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("ayse.celik", "ayse.celik@ogr.edu.tr", "2023001"), "sifre123"));
    }

    @Test
    @DisplayName("Türkçe karakterli kullanıcı adı, geçersiz e-posta ve kısa şifre reddedilir")
    void invalidInput() {
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("çağrı", "cagri@ogr.edu.tr", "9001"), "sifre123"));
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("ayse.celik", "ayse.celik", "9001"), "sifre123"));
        assertThrows(BusinessRuleException.class,
                () -> service.create(data("ayse.celik", "ayse.celik@ogr.edu.tr", "9001"), "123"));
    }

    @Test
    @DisplayName("Bilgiler güncellenir; şifre sıfırlanınca eski şifre geçersiz olur")
    void updateAndResetPassword() throws Exception {
        Student s = service.create(data("ayse.celik", "ayse.celik@ogr.edu.tr", "9001"), "sifre123");
        service.update(s.getId(), new StudentData("ayse.celik", "Ayşe", "Çelik", "ayse.celik@ogr.edu.tr",
                null, "9001", "Fizik", 3, Gender.FEMALE, null));
        service.resetPassword(s.getId(), "yeniSifre1");
        auth.logout();

        assertThrows(AuthenticationException.class, () -> auth.login("ayse.celik", "sifre123"));
        Student loggedIn = (Student) auth.login("ayse.celik", "yeniSifre1");
        assertEquals("Fizik", loggedIn.getDepartment());
        assertEquals(3, loggedIn.getClassYear());
    }

    @Test
    @DisplayName("Yurtta kalan öğrenci pasifleştirilemez; yerleşimsiz öğrenci pasifleştirilebilir")
    void deactivate() {
        assertThrows(BusinessRuleException.class, () -> service.setActive(STUDENT_ZEYNEP, false));
        service.setActive(STUDENT_CAN, false);
        Student can = service.getStudents().stream().map(StudentSummary::student)
                .filter(s -> s.getId() == STUDENT_CAN).findFirst().orElseThrow();
        assertFalse(can.isActive());
    }

    @Test
    @DisplayName("Öğrenci detayı: oda geçmişi ve izin geçmişi gelir")
    void detail() {
        StudentService.StudentDetail d = service.getDetail(STUDENT_MEHMET);
        assertEquals("2022045", d.student().getStudentNo());
        assertTrue(d.activePlacement().isPresent());
        assertEquals(2, d.placements().size());
        assertEquals(1, d.leaveRequests().size());
        assertEquals("Cumhuriyet Mah. No:21, Ankara", d.student().getAddress());
    }

    @Test
    @DisplayName("Yerleşim geçmişi olmayan öğrenci silinir; olan silinemez")
    void delete() {
        assertThrows(BusinessRuleException.class, () -> service.delete(STUDENT_MEHMET));
        Student s = service.create(data("ayse.celik", "ayse.celik@ogr.edu.tr", "9001"), "sifre123");
        service.delete(s.getId());
        assertTrue(service.getStudents().stream().noneMatch(x -> x.student().getId().equals(s.getId())));
    }

    @Test
    @DisplayName("Kayıtla birlikte odaya yerleştirme tek transaction: oda uygun değilse kayıt da oluşmaz")
    void createAndPlace() {
        Student placed = service.createAndPlace(data("ayse.celik", "ayse.celik@ogr.edu.tr", "9001"), "sifre123", ROOM_LALE_102);
        assertEquals("Lale Kız Yurdu - 102", service.getStudents().stream()
                .filter(x -> x.student().getId().equals(placed.getId())).findFirst().orElseThrow().roomLabel());

        // Lale 101 dolu: kayıt geri alınmalı
        assertThrows(BusinessRuleException.class,
                () -> service.createAndPlace(data("fatma.ak", "fatma.ak@ogr.edu.tr", "9002"), "sifre123", ROOM_LALE_101));
        assertTrue(service.getStudents().stream().noneMatch(x -> "9002".equals(x.student().getStudentNo())));
    }
}
