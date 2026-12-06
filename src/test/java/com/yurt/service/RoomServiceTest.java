package com.yurt.service;

import com.yurt.model.Room;
import com.yurt.model.RoomStatus;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Oda yönetimi (RoomService)")
class RoomServiceTest extends DatabaseTest {

    private static final int LALE = 1;
    private static final int CINAR = 2;

    private final RoomService service = new RoomService();

    private static Room room(Integer id, int dormitoryId, String number, int floor, int capacity) {
        Room r = new Room();
        r.setId(id);
        r.setDormitoryId(dormitoryId);
        r.setRoomNumber(number);
        r.setFloor(floor);
        r.setCapacity(capacity);
        return r;
    }

    private Room find(int roomId) {
        return service.getRooms(null).stream().filter(r -> r.getId() == roomId).findFirst().orElseThrow();
    }

    @BeforeEach
    void login() {
        loginAsStaff();
    }

    @Test
    @DisplayName("Yeni oda eklenir, güncellenir ve silinir")
    void crud() {
        Room created = service.create(room(null, LALE, "301", 3, 2));
        assertNotNull(created.getId());

        service.update(room(created.getId(), LALE, "301A", 3, 4));
        Room updated = find(created.getId());
        assertEquals("301A", updated.getRoomNumber());
        assertEquals(4, updated.getCapacity());

        service.delete(created.getId());
        assertTrue(service.getRooms(LALE).stream().noneMatch(r -> r.getId().equals(created.getId())));
    }

    @Test
    @DisplayName("Binanın kat sayısını aşan kat, aralık dışı kapasite ve aynı oda no reddedilir")
    void invalidInput() {
        assertThrows(BusinessRuleException.class, () -> service.create(room(null, CINAR, "501", 5, 2)));
        assertThrows(BusinessRuleException.class, () -> service.create(room(null, LALE, "105", 1, RoomService.MAX_CAPACITY + 1)));
        assertThrows(BusinessRuleException.class, () -> service.create(room(null, LALE, "106", 1, 0)));
        assertThrows(BusinessRuleException.class, () -> service.create(room(null, LALE, "101", 1, 2)));
    }

    @Test
    @DisplayName("Dolu odanın kapasitesi doluluğun altına inemez ve oda başka binaya taşınamaz")
    void occupiedRoomLimits() {
        // Lale 101: 2/2 dolu
        assertThrows(BusinessRuleException.class, () -> service.update(room(ROOM_LALE_101, LALE, "101", 1, 1)));
        // Çınar 101: 1 öğrenci
        assertThrows(BusinessRuleException.class, () -> service.update(room(ROOM_CINAR_101, LALE, "199", 1, 2)));
    }

    @Test
    @DisplayName("Yerleşim geçmişi olan oda silinemez")
    void cannotDeleteRoomWithHistory() {
        // Çınar 102'de Mehmet'in sonlanmış yerleşimi var
        assertThrows(BusinessRuleException.class, () -> service.delete(ROOM_CINAR_102));
    }

    @Test
    @DisplayName("Dolu oda bakıma alınamaz; boş oda kapatılabilir")
    void changeStatus() {
        assertThrows(BusinessRuleException.class, () -> service.changeStatus(ROOM_CINAR_101, RoomStatus.MAINTENANCE));
        service.changeStatus(ROOM_LALE_102, RoomStatus.CLOSED);
        assertEquals(RoomStatus.CLOSED, find(ROOM_LALE_102).getStatus());
    }

    @Test
    @DisplayName("Öğrenci oda ekleyemez")
    void studentCannotCreate() {
        loginAsStudent("ogrenci1");
        assertThrows(BusinessRuleException.class, () -> service.create(room(null, LALE, "999", 1, 2)));
    }
}
