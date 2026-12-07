package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.DormitoryDao;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.RoomDao;
import com.yurt.dao.TransactionManager;
import com.yurt.model.Dormitory;
import com.yurt.model.DormitoryGender;
import com.yurt.model.Gender;

import java.util.List;
import java.util.Map;

/** Bina işlemleri ve binalarla ilgili iş kuralları. */
public class DormitoryService {

    public static final int MAX_FLOORS = 50;

    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_dormitories_name", "Bu adla kayıtlı başka bir bina var.",
            "fk_rooms_dormitory", "Odası bulunan bina silinemez. Önce odalarını silin.");

    private final DormitoryDao dormitoryDao;
    private final RoomDao roomDao;
    private final PlacementDao placementDao;

    public DormitoryService() {
        this(new DormitoryDao(), new RoomDao(), new PlacementDao());
    }

    public DormitoryService(DormitoryDao dormitoryDao, RoomDao roomDao, PlacementDao placementDao) {
        this.dormitoryDao = dormitoryDao;
        this.roomDao = roomDao;
        this.placementDao = placementDao;
    }

    public List<Dormitory> getAll() {
        Authorization.requireStaff();
        return dormitoryDao.findAll();
    }

    public Dormitory create(Dormitory d) {
        Authorization.requireStaff();
        validate(d);
        try {
            return dormitoryDao.insert(normalized(d));
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    /**
     * Binayı günceller. Kurallar:
     * <ul>
     *   <li>Bina türü, binada kalan öğrencilerle uyumsuz hale getirilemez.</li>
     *   <li>Kat sayısı, mevcut odaların bulunduğu en yüksek katın altına indirilemez.</li>
     * </ul>
     */
    public void update(Dormitory d) {
        Authorization.requireStaff();
        validate(d);
        try {
            TransactionManager.inTransaction(() -> {
                Dormitory current = dormitoryDao.findByIdForUpdate(d.getId())
                        .orElseThrow(() -> new BusinessRuleException("Bina bulunamadı."));

                if (d.getGender() != current.getGender() && d.getGender() != DormitoryGender.MIXED) {
                    Gender required = d.getGender() == DormitoryGender.FEMALE ? Gender.FEMALE : Gender.MALE;
                    int conflicting = placementDao.countActiveInDormitoryWithGenderOtherThan(d.getId(), required);
                    if (conflicting > 0) {
                        throw new BusinessRuleException("Binada türle uyumsuz " + conflicting
                                + " öğrenci kalıyor. Bina türü '" + d.getGender().getDisplayName()
                                + "' yapılamaz.");
                    }
                }
                int maxFloor = roomDao.maxFloorInDormitory(d.getId());
                if (d.getFloorCount() < maxFloor) {
                    throw new BusinessRuleException("Binada " + maxFloor + ". katta oda var; kat sayısı "
                            + maxFloor + "'den az olamaz.");
                }
                dormitoryDao.update(normalized(d));
                return null;
            });
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    /** Odası olmayan binayı siler. */
    public void delete(int dormitoryId) {
        Authorization.requireStaff();
        Dormitory d = dormitoryDao.findById(dormitoryId)
                .orElseThrow(() -> new BusinessRuleException("Bina bulunamadı."));
        if (d.getRoomCount() > 0) {
            throw new BusinessRuleException(d.getName() + " binasında " + d.getRoomCount()
                    + " oda var. Bina silinmeden önce odaları silinmelidir.");
        }
        try {
            dormitoryDao.deleteById(dormitoryId);
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }

    private static void validate(Dormitory d) {
        if (d.getName() == null || d.getName().isBlank()) {
            throw new BusinessRuleException("Bina adı yazılmalıdır.");
        }
        if (d.getName().trim().length() > 100) {
            throw new BusinessRuleException("Bina adı en fazla 100 karakter olabilir.");
        }
        if (d.getGender() == null) {
            throw new BusinessRuleException("Bina türü seçilmelidir.");
        }
        if (d.getFloorCount() < 1 || d.getFloorCount() > MAX_FLOORS) {
            throw new BusinessRuleException("Kat sayısı 1 ile " + MAX_FLOORS + " arasında olmalıdır.");
        }
        if (d.getAddress() != null && d.getAddress().trim().length() > 255) {
            throw new BusinessRuleException("Adres en fazla 255 karakter olabilir.");
        }
    }

    private static Dormitory normalized(Dormitory d) {
        d.setName(d.getName().trim());
        d.setAddress(d.getAddress() == null || d.getAddress().isBlank() ? null : d.getAddress().trim());
        return d;
    }
}
