package com.yurt.service;

import com.yurt.model.Dormitory;
import com.yurt.service.DashboardService.StaffDashboard;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Genel Bakış özeti (DashboardService)")
class DashboardServiceTest extends DatabaseTest {

    private final DashboardService service = new DashboardService();

    @Test
    @DisplayName("Örnek veri için sayılar doğru hesaplanır")
    void seedFigures() {
        loginAsStaff();
        StaffDashboard d = service.getStaffDashboard();

        assertEquals(13, d.capacity(), "Bakımdaki oda (1 yatak) kapasiteye sayılmaz");
        assertEquals(3, d.occupied());
        assertEquals(10, d.freeBeds());
        assertEquals(23, d.occupancyPercent());
        assertEquals(1, d.unplacedStudents());
        assertEquals(1, d.pendingLeaves());
        assertEquals(1, d.latestPending().size());
        assertEquals(List.of("Çınar Erkek Yurdu", "Lale Kız Yurdu"),
                d.dormitories().stream().map(Dormitory::getName).toList());
    }

    @Test
    @DisplayName("Bugünü kapsayan onaylı izin 'bugün izinli' sayısına eklenir")
    void onLeaveToday() {
        loginAsStaff();
        // Zeynep'in örnek talebini kapat, bugün için yeni talep açıp onayla
        LeaveRequestService leaves = LeaveRequestService.createDefault();
        leaves.reject(1, "Test");
        loginAsStudent("ogrenci1");
        int id = leaves.createRequest(LocalDate.now(), LocalDate.now(), "İzmir", "Aile").getId();
        loginAsStaff();
        leaves.approve(id, null);

        assertEquals(1, service.getStaffDashboard().onLeaveToday());
    }

    @Test
    @DisplayName("Kapasite yokken yüzde 0 olur (sıfıra bölme hatası yok)")
    void zeroCapacity() {
        StaffDashboard empty = new StaffDashboard(0, 0, 0, 0, 0, List.of(), List.of());
        assertEquals(0, empty.occupancyPercent());
        assertEquals(0, empty.freeBeds());
    }

    @Test
    @DisplayName("Öğrenci özeti göremez")
    void studentCannotView() {
        loginAsStudent("ogrenci1");
        assertThrows(BusinessRuleException.class, service::getStaffDashboard);
    }
}
