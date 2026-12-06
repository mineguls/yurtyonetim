package com.yurt.service;

import com.yurt.model.Dormitory;
import com.yurt.model.DormitoryGender;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Bina yönetimi (DormitoryService)")
class DormitoryServiceTest extends DatabaseTest {

    private static final int LALE = 1;
    private static final int CINAR = 2;

    private final DormitoryService service = new DormitoryService();

    private static Dormitory dorm(Integer id, String name, DormitoryGender gender, int floors) {
        Dormitory d = new Dormitory();
        d.setId(id);
        d.setName(name);
        d.setGender(gender);
        d.setFloorCount(floors);
        d.setAddress("Kampüs");
        return d;
    }

    @BeforeEach
    void login() {
        loginAsStaff();
    }

    @Test
    @DisplayName("Yeni bina eklenir ve listede görünür")
    void create() {
        Dormitory created = service.create(dorm(null, "Papatya Karma Yurdu", DormitoryGender.MIXED, 2));
        assertNotNull(created.getId());
        assertTrue(service.getAll().stream().anyMatch(d -> d.getName().equals("Papatya Karma Yurdu")));
    }

    @Test
    @DisplayName("Boş ad, 0 kat ve aynı adlı bina reddedilir")
    void invalidInput() {
        assertThrows(BusinessRuleException.class, () -> service.create(dorm(null, " ", DormitoryGender.MIXED, 2)));
        assertThrows(BusinessRuleException.class, () -> service.create(dorm(null, "Yeni", DormitoryGender.MIXED, 0)));
        BusinessRuleException duplicate = assertThrows(BusinessRuleException.class,
                () -> service.create(dorm(null, "Lale Kız Yurdu", DormitoryGender.FEMALE, 2)));
        assertFalse(duplicate.getMessage().contains("Duplicate"), "Veritabanı hatası kullanıcıya Türkçe çevrilmeli");
    }

    @Test
    @DisplayName("Kız öğrencilerin kaldığı bina Erkek yapılamaz; Karma yapılabilir")
    void genderChangeWithResidents() {
        assertThrows(BusinessRuleException.class,
                () -> service.update(dorm(LALE, "Lale Kız Yurdu", DormitoryGender.MALE, 3)));
        assertDoesNotThrow(() -> service.update(dorm(LALE, "Lale Kız Yurdu", DormitoryGender.MIXED, 3)));
    }

    @Test
    @DisplayName("Kat sayısı mevcut odaların katının altına indirilemez")
    void floorCountBelowRooms() {
        assertThrows(BusinessRuleException.class,
                () -> service.update(dorm(CINAR, "Çınar Erkek Yurdu", DormitoryGender.MALE, 1)));
    }

    @Test
    @DisplayName("Odası olan bina silinemez, boş bina silinir")
    void delete() {
        assertThrows(BusinessRuleException.class, () -> service.delete(LALE));
        Dormitory empty = service.create(dorm(null, "Silinecek Yurt", DormitoryGender.MIXED, 1));
        service.delete(empty.getId());
        assertTrue(service.getAll().stream().noneMatch(d -> d.getId().equals(empty.getId())));
    }

    @Test
    @DisplayName("Öğrenci bina ekleyemez")
    void studentCannotCreate() {
        loginAsStudent("ogrenci1");
        assertThrows(BusinessRuleException.class,
                () -> service.create(dorm(null, "Yetkisiz Yurt", DormitoryGender.MIXED, 1)));
    }
}
