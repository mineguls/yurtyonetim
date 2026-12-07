package com.yurt.service;

import com.yurt.dao.PlacementDao;
import com.yurt.dao.UserDao;
import com.yurt.model.Gender;
import com.yurt.model.Notification;
import com.yurt.model.Placement;
import com.yurt.model.PlacementStatus;
import com.yurt.model.Room;
import com.yurt.model.RoomStatus;
import com.yurt.model.Student;
import com.yurt.service.StudentService.StudentData;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Yerleştirme ve oda taşıma (PlacementService)")
class PlacementServiceTest extends DatabaseTest {

    private final PlacementService service = new PlacementService();
    private final UserDao userDao = new UserDao();

    private Student student(int id) {
        return (Student) userDao.findById(id).orElseThrow();
    }

    private Placement activeOf(int studentId) {
        return service.getActivePlacementOf(studentId).orElseThrow();
    }

    private List<String> notificationTitlesOf(String username) {
        loginAsStudent(username);
        return new NotificationService().getMyNotifications().stream().map(Notification::getTitle).toList();
    }

    @BeforeEach
    void login() {
        loginAsStaff();
    }

    @Nested
    @DisplayName("Yerleştirme")
    class Place {

        @Test
        @DisplayName("Uygun odalar: müsait, boş yatağı olan ve cinsiyete uygun")
        void suitableRooms() {
            List<Room> rooms = service.getSuitableRoomsFor(student(STUDENT_CAN)); // erkek
            assertFalse(rooms.isEmpty());
            for (Room r : rooms) {
                assertEquals(RoomStatus.AVAILABLE, r.getStatus());
                assertFalse(r.isFull());
                assertTrue(r.getDormitoryGender().accepts(Gender.MALE), r.getLabel());
            }
        }

        @Test
        @DisplayName("Öğrenci odaya yerleştirilir ve bildirim alır")
        void place() {
            Placement p = service.placeStudent(student(STUDENT_CAN), ROOM_CINAR_101);
            assertEquals(ROOM_CINAR_101, p.getRoomId());
            assertEquals(LocalDate.now(), p.getStartDate());
            assertTrue(service.getUnplacedStudents().stream().noneMatch(s -> s.getId() == STUDENT_CAN));
            assertTrue(notificationTitlesOf("ogrenci4").contains("Odaya yerleştirildiniz"));
        }

        @Test
        @DisplayName("Cinsiyete uymayan, bakımdaki, dolu oda ve ikinci yerleşim reddedilir")
        void rules() {
            Student can = student(STUDENT_CAN);
            assertThrows(BusinessRuleException.class, () -> service.placeStudent(can, ROOM_LALE_102));
            assertThrows(BusinessRuleException.class, () -> service.placeStudent(can, ROOM_CINAR_201_MAINTENANCE));
            assertThrows(BusinessRuleException.class, () -> service.placeStudent(student(STUDENT_MEHMET), ROOM_CINAR_102));

            Student deniz = new StudentService().create(new StudentData("deniz.ak", "Deniz", "Ak",
                    "deniz.ak@ogr.edu.tr", null, "2026050", "Tarih", 1, Gender.FEMALE, null), "sifre123");
            BusinessRuleException full = assertThrows(BusinessRuleException.class,
                    () -> service.placeStudent(deniz, ROOM_LALE_101)); // 2/2
            assertTrue(full.getMessage().contains("dolu"), full.getMessage());
        }

        @Test
        @DisplayName("Kapalı odaya yerleştirme yapılamaz")
        void closedRoom() {
            new RoomService().changeStatus(ROOM_CINAR_102, RoomStatus.CLOSED);
            assertThrows(BusinessRuleException.class, () -> service.placeStudent(student(STUDENT_CAN), ROOM_CINAR_102));
        }

        @Test
        @DisplayName("Öğrenci yerleştirme yapamaz")
        void studentCannotPlace() {
            Student can = student(STUDENT_CAN);
            loginAsStudent("ogrenci1");
            assertThrows(BusinessRuleException.class, () -> service.placeStudent(can, ROOM_CINAR_101));
        }
    }

    @Nested
    @DisplayName("Sonlandırma")
    class End {

        @Test
        @DisplayName("Yerleşim sonlandırılınca oda boşalır; tekrar sonlandırılamaz")
        void end() {
            Placement mehmet = activeOf(STUDENT_MEHMET);
            service.endPlacement(mehmet.getId());

            Placement ended = new PlacementDao().findById(mehmet.getId()).orElseThrow();
            assertEquals(PlacementStatus.ENDED, ended.getStatus());
            assertEquals(LocalDate.now(), ended.getEndDate());
            assertTrue(service.getActivePlacementOf(STUDENT_MEHMET).isEmpty());
            assertThrows(BusinessRuleException.class, () -> service.endPlacement(mehmet.getId()));
            assertTrue(notificationTitlesOf("ogrenci3").contains("Yerleşiminiz sonlandırıldı"));
        }
    }

    @Nested
    @DisplayName("Başka odaya taşıma")
    class Transfer {

        @Test
        @DisplayName("Taşınabilecek odalar mevcut odayı içermez")
        void targetsExcludeCurrentRoom() {
            Placement mehmet = activeOf(STUDENT_MEHMET);
            List<Room> targets = service.getTransferTargets(mehmet);
            assertTrue(targets.stream().noneMatch(r -> r.getId() == mehmet.getRoomId()));
            assertTrue(targets.stream().anyMatch(r -> r.getId() == ROOM_CINAR_102));
        }

        @Test
        @DisplayName("Eski yerleşim bugün biter, yeni oda bugün başlar, öğrenci bildirim alır")
        void transfer() {
            Placement old = activeOf(STUDENT_MEHMET);
            Placement moved = service.transferStudent(old.getId(), ROOM_CINAR_102);

            assertEquals(ROOM_CINAR_102, moved.getRoomId());
            assertEquals(LocalDate.now(), moved.getStartDate());
            assertEquals(moved.getId(), activeOf(STUDENT_MEHMET).getId());
            assertEquals(PlacementStatus.ENDED, new PlacementDao().findById(old.getId()).orElseThrow().getStatus());
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(old.getId(), ROOM_CINAR_101),
                    "Sonlanmış yerleşim tekrar taşınamaz");
            assertTrue(notificationTitlesOf("ogrenci3").contains("Odanız değiştirildi"));
        }

        @Test
        @DisplayName("Aynı oda, bakımdaki oda, cinsiyete uymayan oda ve dolu oda reddedilir")
        void rules() {
            Placement mehmet = activeOf(STUDENT_MEHMET);
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(mehmet.getId(), ROOM_CINAR_101));
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(mehmet.getId(), ROOM_CINAR_201_MAINTENANCE));
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(mehmet.getId(), ROOM_LALE_102));

            // Elif'i Lale 101'den 102'ye taşı, Zeynep'i de; sonra Lale 102 (2/2) doludur
            service.transferStudent(activeOf(STUDENT_ELIF).getId(), ROOM_LALE_102);
            service.transferStudent(activeOf(STUDENT_ZEYNEP).getId(), ROOM_LALE_102);
            Student deniz = new StudentService().create(new StudentData("deniz.ak", "Deniz", "Ak",
                    "deniz.ak@ogr.edu.tr", null, "2026050", "Tarih", 1, Gender.FEMALE, null), "sifre123");
            Placement denizP = service.placeStudent(deniz, ROOM_LALE_101);
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(denizP.getId(), ROOM_LALE_102));
        }

        @Test
        @DisplayName("Kural ihlalinde mevcut yerleşim olduğu gibi kalır")
        void failedTransferChangesNothing() {
            Placement before = activeOf(STUDENT_MEHMET);
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(before.getId(), ROOM_LALE_102));
            Placement after = activeOf(STUDENT_MEHMET);
            assertEquals(before.getId(), after.getId());
            assertEquals(PlacementStatus.ACTIVE, after.getStatus());
        }

        @Test
        @DisplayName("Öğrenci taşıma yapamaz")
        void studentCannotTransfer() {
            int placementId = activeOf(STUDENT_MEHMET).getId();
            loginAsStudent("ogrenci1");
            assertThrows(BusinessRuleException.class, () -> service.transferStudent(placementId, ROOM_CINAR_102));
        }
    }

    @Nested
    @DisplayName("Öğrencinin odası")
    class MyRoomView {

        @Test
        @DisplayName("Öğrenci odasını, kapasitesini ve oda arkadaşlarının temel bilgilerini görür")
        void roomAndRoommates() {
            loginAsStudent("ogrenci1"); // Zeynep, Lale 101 (Elif ile)
            PlacementService.MyRoom room = service.getMyRoom().orElseThrow();
            assertEquals(ROOM_LALE_101, room.room().getId());
            assertEquals(2, room.room().getCapacity());
            assertNotNull(room.room().getFeatures());
            assertEquals(List.of("Elif Demir"), room.roommates().stream().map(PlacementService.Roommate::fullName).toList());
        }

        @Test
        @DisplayName("Tek kalan öğrencinin oda arkadaşı yoktur; yerleşimsiz öğrenci için oda boş döner")
        void aloneOrUnplaced() {
            loginAsStudent("ogrenci3"); // Mehmet, Çınar 101 tek başına
            assertTrue(service.getMyRoom().orElseThrow().roommates().isEmpty());
            loginAsStudent("ogrenci4"); // Can, yerleşimsiz
            assertTrue(service.getMyRoom().isEmpty());
        }

        @Test
        @DisplayName("Öğrenci başka öğrencinin yerleşimini ve personel listelerini göremez")
        void readAccess() {
            loginAsStudent("ogrenci1");
            assertTrue(service.getActivePlacementOf(STUDENT_ZEYNEP).isPresent());
            assertThrows(BusinessRuleException.class, () -> service.getActivePlacementOf(STUDENT_MEHMET));
            assertThrows(BusinessRuleException.class, service::getActivePlacements);
            assertThrows(BusinessRuleException.class, service::getUnplacedStudents);
            assertThrows(BusinessRuleException.class, () -> new RoomService().getRooms(null));
        }
    }
}
