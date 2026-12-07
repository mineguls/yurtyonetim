package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.DormitoryDao;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.RoomDao;
import com.yurt.dao.TransactionManager;
import com.yurt.model.Dormitory;
import com.yurt.model.Room;
import com.yurt.model.RoomStatus;

import java.util.List;
import java.util.Map;

/** Oda işlemleri ve odalarla ilgili iş kuralları. */
public class RoomService {

    public static final int MIN_CAPACITY = 1;
    public static final int MAX_CAPACITY = 8;
    public static final int MAX_FEATURES_LENGTH = 255;

    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_rooms_dorm_number", "Bu binada aynı numaralı bir oda zaten var.",
            "fk_placements_room", "Yerleşim geçmişi olan oda silinemez. Bunun yerine odayı 'Kapalı' durumuna alın.");

    private final RoomDao roomDao;
    private final DormitoryDao dormitoryDao;
    private final PlacementDao placementDao;

    public RoomService() {
        this(new RoomDao(), new DormitoryDao(), new PlacementDao());
    }

    public RoomService(RoomDao roomDao, DormitoryDao dormitoryDao, PlacementDao placementDao) {
        this.roomDao = roomDao;
        this.dormitoryDao = dormitoryDao;
        this.placementDao = placementDao;
    }

    /** dormitoryId null ise tüm binaların odalarını döndürür. */
    public List<Room> getRooms(Integer dormitoryId) {
        Authorization.requireStaff();
        return dormitoryId == null ? roomDao.findAll() : roomDao.findByDormitory(dormitoryId);
    }

    /** Yeni oda ekler (durumu "Müsait" olarak başlar). */
    public Room create(Room r) {
        Authorization.requireStaff();
        validateBasics(r);
        try {
            return TransactionManager.inTransaction(() -> {
                Dormitory dorm = dormitoryDao.findByIdForUpdate(r.getDormitoryId())
                        .orElseThrow(() -> new BusinessRuleException("Bina bulunamadı."));
                validateFloor(r, dorm);
                r.setRoomNumber(r.getRoomNumber().trim());
                r.setStatus(RoomStatus.AVAILABLE);
                return roomDao.insert(r);
            });
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    /**
     * Oda bilgilerini günceller (durum hariç; durum {@link #changeStatus} ile değişir). Kurallar:
     * <ul>
     *   <li>Kapasite, odada kalan öğrenci sayısının altına indirilemez.</li>
     *   <li>İçinde öğrenci olan oda başka bir binaya taşınamaz.</li>
     *   <li>Kat, binanın kat sayısını aşamaz.</li>
     * </ul>
     */
    public void update(Room r) {
        Authorization.requireStaff();
        validateBasics(r);
        try {
            TransactionManager.inTransaction(() -> {
                Room current = roomDao.findByIdForUpdate(r.getId())
                        .orElseThrow(() -> new BusinessRuleException("Oda bulunamadı."));
                Dormitory dorm = dormitoryDao.findById(r.getDormitoryId())
                        .orElseThrow(() -> new BusinessRuleException("Bina bulunamadı."));
                validateFloor(r, dorm);

                if (r.getCapacity() < current.getOccupancy()) {
                    throw new BusinessRuleException(current.getLabel() + " odasında " + current.getOccupancy()
                            + " öğrenci kalıyor; kapasite " + current.getOccupancy() + "'den az olamaz.");
                }
                if (r.getDormitoryId() != current.getDormitoryId() && current.getOccupancy() > 0) {
                    throw new BusinessRuleException("İçinde öğrenci kalan oda başka bir binaya taşınamaz.");
                }
                r.setRoomNumber(r.getRoomNumber().trim());
                r.setStatus(current.getStatus()); // Durum bu işlemle değişmez
                roomDao.update(r);
                return null;
            });
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    /** Hiç yerleşim kaydı olmayan odayı siler. */
    public void delete(int roomId) {
        Authorization.requireStaff();
        Room room = roomDao.findById(roomId).orElseThrow(() -> new BusinessRuleException("Oda bulunamadı."));
        if (placementDao.countByRoom(roomId) > 0) {
            throw new BusinessRuleException(room.getLabel()
                    + " odasının yerleşim geçmişi var; silinemez. Bunun yerine odayı 'Kapalı' durumuna alın.");
        }
        try {
            roomDao.deleteById(roomId);
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    /**
     * Oda durumunu değiştirir.
     * Kural: İçinde öğrenci bulunan oda bakıma alınamaz veya kapatılamaz.
     */
    public void changeStatus(int roomId, RoomStatus newStatus) {
        Authorization.requireStaff();
        if (newStatus == null) {
            throw new BusinessRuleException("Yeni durum seçilmelidir.");
        }
        TransactionManager.inTransaction(() -> {
            Room room = roomDao.findByIdForUpdate(roomId)
                    .orElseThrow(() -> new BusinessRuleException("Oda bulunamadı."));
            if (room.getStatus() == newStatus) {
                return null;
            }
            if (newStatus != RoomStatus.AVAILABLE && room.getOccupancy() > 0) {
                throw new BusinessRuleException(room.getLabel() + " odasında " + room.getOccupancy()
                        + " öğrenci kalıyor. Oda '" + newStatus.getDisplayName()
                        + "' durumuna alınmadan önce öğrenciler başka odaya taşınmalıdır.");
            }
            roomDao.updateStatus(roomId, newStatus);
            return null;
        });
    }

    private static void validateBasics(Room r) {
        if (r.getRoomNumber() == null || r.getRoomNumber().isBlank()) {
            throw new BusinessRuleException("Oda numarası yazılmalıdır.");
        }
        if (r.getRoomNumber().trim().length() > 10) {
            throw new BusinessRuleException("Oda numarası en fazla 10 karakter olabilir.");
        }
        if (r.getCapacity() < MIN_CAPACITY || r.getCapacity() > MAX_CAPACITY) {
            throw new BusinessRuleException("Kapasite " + MIN_CAPACITY + " ile " + MAX_CAPACITY + " arasında olmalıdır.");
        }
        if (r.getFeatures() != null && r.getFeatures().trim().length() > MAX_FEATURES_LENGTH) {
            throw new BusinessRuleException("Özellikler en fazla " + MAX_FEATURES_LENGTH + " karakter olabilir.");
        }
        r.setFeatures(r.getFeatures() == null || r.getFeatures().isBlank() ? null : r.getFeatures().trim());
    }

    private static void validateFloor(Room r, Dormitory dorm) {
        if (r.getFloor() < 0 || r.getFloor() > dorm.getFloorCount()) {
            throw new BusinessRuleException(dorm.getName() + " " + dorm.getFloorCount()
                    + " katlıdır; kat 0 (zemin) ile " + dorm.getFloorCount() + " arasında olmalıdır.");
        }
    }
}
