package com.yurt.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Model sınıflarındaki küçük kurallar (veritabanı gerektirmez). */
@DisplayName("Model kuralları")
class ModelRulesTest {

    @Test
    @DisplayName("Bina cinsiyeti: kız yurdu yalnız kadın, erkek yurdu yalnız erkek, karma herkes")
    void dormitoryGenderAccepts() {
        assertTrue(DormitoryGender.FEMALE.accepts(Gender.FEMALE));
        assertFalse(DormitoryGender.FEMALE.accepts(Gender.MALE));
        assertTrue(DormitoryGender.MALE.accepts(Gender.MALE));
        assertFalse(DormitoryGender.MALE.accepts(Gender.FEMALE));
        assertTrue(DormitoryGender.MIXED.accepts(Gender.FEMALE));
        assertTrue(DormitoryGender.MIXED.accepts(Gender.MALE));
    }

    @Test
    @DisplayName("Oda: boş yatak, doluluk ve etiket")
    void roomOccupancy() {
        Room r = new Room();
        r.setDormitoryName("Lale Kız Yurdu");
        r.setRoomNumber("101");
        r.setCapacity(2);

        r.setOccupancy(1);
        assertEquals(1, r.getFreeBeds());
        assertFalse(r.isFull());

        r.setOccupancy(2);
        assertEquals(0, r.getFreeBeds());
        assertTrue(r.isFull());
        assertEquals("Lale Kız Yurdu - 101", r.getLabel());
    }

    @Test
    @DisplayName("İzin süresi başlangıç ve bitiş günlerini içerir")
    void leaveDayCount() {
        LeaveRequest r = new LeaveRequest();
        r.setStartDate(LocalDate.of(2026, 12, 19));
        r.setEndDate(LocalDate.of(2026, 12, 21));
        assertEquals(3, r.getDayCount());

        r.setEndDate(r.getStartDate());
        assertEquals(1, r.getDayCount());
    }
}
