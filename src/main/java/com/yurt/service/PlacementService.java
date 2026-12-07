package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.NotificationDao;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.RoomDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.model.Notification;
import com.yurt.model.Placement;
import com.yurt.model.PlacementStatus;
import com.yurt.model.Room;
import com.yurt.model.RoomStatus;
import com.yurt.model.Student;
import com.yurt.security.Session;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Öğrencilerin odalara yerleştirilmesi, odalar arası taşınması ve yerleşimlerin sonlandırılması.
 * <p>
 * Bir odanın öğrenci kabul edebilmesi için (yerleştirme ve taşımada ortak):
 * <ol>
 *   <li>Oda "Müsait" durumda olmalıdır.</li>
 *   <li>Binanın cinsiyeti öğrenciyle uyumlu olmalıdır.</li>
 *   <li>Odada boş yatak olmalıdır.</li>
 * </ol>
 * Ayrıca öğrencinin aynı anda yalnızca bir aktif yerleşimi olabilir.
 * Kontroller transaction içinde ve hedef oda satırı kilitlenerek yapılır.
 * Her işlemde öğrenciye bildirim gönderilir (aynı transaction içinde).
 */
public class PlacementService {

    private static final Locale TR = Locale.forLanguageTag("tr");

    /** Oda arkadaşının öğrencilere gösterilmesine izin verilen temel bilgileri (iletişim bilgisi yok). */
    public record Roommate(String fullName, String department, int classYear) {
    }

    /**
     * Öğrencinin "Odam" ekranı bilgisi.
     *
     * @param placement aktif yerleşim
     * @param room      oda (bina, numara, kat, kapasite, doluluk, özellikler)
     * @param roommates aynı odada kalan diğer öğrenciler
     */
    public record MyRoom(Placement placement, Room room, List<Roommate> roommates) {
    }

    private final PlacementDao placementDao;
    private final RoomDao roomDao;
    private final UserDao userDao;
    private final NotificationDao notificationDao;

    public PlacementService() {
        this(new PlacementDao(), new RoomDao(), new UserDao(), new NotificationDao());
    }

    public PlacementService(PlacementDao placementDao, RoomDao roomDao, UserDao userDao, NotificationDao notificationDao) {
        this.placementDao = placementDao;
        this.roomDao = roomDao;
        this.userDao = userDao;
        this.notificationDao = notificationDao;
    }

    public List<Placement> getActivePlacements() {
        Authorization.requireStaff();
        return placementDao.findActive();
    }

    /** Öğrencinin aktif yerleşimi; personel herkesinkini, öğrenci yalnızca kendisininkini görebilir. */
    public Optional<Placement> getActivePlacementOf(int studentId) {
        Authorization.requireStaffOrSelf(studentId);
        return placementDao.findActiveByStudent(studentId);
    }

    /**
     * Oturumdaki öğrencinin odası, kapasitesi ve oda arkadaşları.
     * Oda arkadaşları için yalnızca ad soyad, bölüm ve sınıf gösterilir; iletişim bilgileri paylaşılmaz.
     * Öğrenci bir odaya yerleşmemişse boş döner.
     */
    public Optional<MyRoom> getMyRoom() {
        Student me = Authorization.requireStudent();
        return placementDao.findActiveByStudent(me.getId()).map(p -> {
            Room room = roomDao.findById(p.getRoomId())
                    .orElseThrow(() -> new BusinessRuleException("Oda bulunamadı."));
            List<Roommate> roommates = userDao.findRoommates(p.getRoomId(), me.getId()).stream()
                    .map(s -> new Roommate(s.getFullName(), s.getDepartment(), s.getClassYear()))
                    .toList();
            return new MyRoom(p, room, roommates);
        });
    }

    public List<Student> getUnplacedStudents() {
        Authorization.requireStaff();
        return userDao.findStudentsWithoutActivePlacement();
    }

    /** Öğrencinin yerleştirilebileceği odalar: müsait, boş yatağı olan ve cinsiyeti uyumlu binadaki odalar. */
    public List<Room> getSuitableRoomsFor(Student student) {
        Authorization.requireStaff();
        return roomDao.findAll().stream()
                .filter(r -> r.getStatus() == RoomStatus.AVAILABLE)
                .filter(r -> !r.isFull())
                .filter(r -> r.getDormitoryGender().accepts(student.getGender()))
                .toList();
    }

    /** Aktif yerleşimdeki öğrencinin taşınabileceği odalar (mevcut odası hariç). */
    public List<Room> getTransferTargets(Placement placement) {
        Authorization.requireStaff();
        Student student = findStudent(placement.getStudentId());
        return getSuitableRoomsFor(student).stream()
                .filter(r -> r.getId() != placement.getRoomId())
                .toList();
    }

    /** Öğrenciyi odaya yerleştirir ve oluşan kaydı döndürür. */
    public Placement placeStudent(Student student, int roomId) {
        Authorization.requireStaff();
        if (student == null || student.getId() == null) {
            throw new BusinessRuleException("Yerleştirilecek öğrenci seçilmelidir.");
        }
        try {
            return TransactionManager.inTransaction(() -> {
                // Oda kilitlenir: aynı anda başka bir yerleştirme bu odayı bekler
                Room room = lockRoomFor(student, roomId);
                placementDao.findActiveByStudent(student.getId()).ifPresent(p -> {
                    throw new BusinessRuleException(student.getFullName()
                            + " zaten " + p.getRoomLabel() + " odasında kalıyor.");
                });

                Placement created = insertPlacement(student.getId(), roomId, LocalDate.now());
                notify(student.getId(), "Odaya yerleştirildiniz",
                        room.getLabel() + " numaralı odaya yerleştirildiniz.");
                return created;
            });
        } catch (DaoException e) {
            // Son savunma hattı: veritabanındaki UNIQUE (active_student_id) kısıtı
            if (e.getMessage() != null && e.getMessage().contains("uq_placements_active_student")) {
                throw new BusinessRuleException(student.getFullName() + " zaten bir odaya yerleştirilmiş.");
            }
            throw e;
        }
    }

    /**
     * Öğrenciyi başka bir odaya taşır: mevcut yerleşim bugün itibarıyla sonlandırılır ve
     * yeni odada yeni bir yerleşim başlatılır (tek transaction; yarım kalmaz).
     */
    public Placement transferStudent(int placementId, int newRoomId) {
        Authorization.requireStaff();
        return TransactionManager.inTransaction(() -> {
            Placement current = placementDao.findByIdForUpdate(placementId)
                    .orElseThrow(() -> new BusinessRuleException("Yerleşim kaydı bulunamadı."));
            if (!current.isActive()) {
                throw new BusinessRuleException("Sonlandırılmış bir yerleşim taşınamaz.");
            }
            if (current.getRoomId() == newRoomId) {
                throw new BusinessRuleException("Öğrenci zaten bu odada kalıyor.");
            }
            Student student = findStudent(current.getStudentId());
            Room target = lockRoomFor(student, newRoomId);

            LocalDate switchDate = endDateFor(current);
            placementDao.end(placementId, switchDate);
            Placement created = insertPlacement(student.getId(), newRoomId, switchDate);

            notify(student.getId(), "Odanız değiştirildi",
                    current.getRoomLabel() + " odasından " + target.getLabel() + " odasına taşındınız.");
            return created;
        });
    }

    /** Aktif yerleşimi bugünün tarihiyle sonlandırır (öğrenci yurttan ayrılır). */
    public void endPlacement(int placementId) {
        Authorization.requireStaff();
        TransactionManager.inTransaction(() -> {
            Placement p = placementDao.findByIdForUpdate(placementId)
                    .orElseThrow(() -> new BusinessRuleException("Yerleşim kaydı bulunamadı."));
            if (!p.isActive()) {
                throw new BusinessRuleException("Bu yerleşim zaten sonlandırılmış.");
            }
            LocalDate endDate = endDateFor(p);
            placementDao.end(placementId, endDate);
            notify(p.getStudentId(), "Yerleşiminiz sonlandırıldı",
                    p.getRoomLabel() + " odasındaki yerleşiminiz " + endDate.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                            + " itibarıyla sonlandırıldı.");
            return null;
        });
    }

    // ------------------------------------------------------------------

    /** Hedef odayı kilitler ve öğrenciyi kabul edip edemeyeceğini kontrol eder. */
    private Room lockRoomFor(Student student, int roomId) {
        Room room = roomDao.findByIdForUpdate(roomId)
                .orElseThrow(() -> new BusinessRuleException("Oda bulunamadı."));
        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new BusinessRuleException(room.getLabel() + " odası şu anda '"
                    + room.getStatus().getDisplayName() + "' durumunda; yerleştirme yapılamaz.");
        }
        if (!room.getDormitoryGender().accepts(student.getGender())) {
            throw new BusinessRuleException(room.getDormitoryName() + " yalnızca "
                    + room.getDormitoryGender().getDisplayName().toLowerCase(TR) + " öğrencilere ayrılmıştır.");
        }
        if (placementDao.countActiveByRoom(roomId) >= room.getCapacity()) {
            throw new BusinessRuleException(room.getLabel() + " odası dolu.");
        }
        return room;
    }

    private Placement insertPlacement(int studentId, int roomId, LocalDate startDate) {
        Placement p = new Placement();
        p.setStudentId(studentId);
        p.setRoomId(roomId);
        p.setStartDate(startDate);
        p.setStatus(PlacementStatus.ACTIVE);
        p.setCreatedBy(Session.getInstance().getCurrentUser().map(u -> u.getId()).orElse(null));
        placementDao.insert(p);
        return placementDao.findById(p.getId()).orElse(p);
    }

    /** Bitiş tarihi bugün; ancak başlangıçtan önce olamaz (veritabanında CHECK kısıtı var). */
    private static LocalDate endDateFor(Placement p) {
        LocalDate today = LocalDate.now();
        return today.isBefore(p.getStartDate()) ? p.getStartDate() : today;
    }

    private Student findStudent(int studentId) {
        return userDao.findById(studentId)
                .filter(Student.class::isInstance)
                .map(Student.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Öğrenci bulunamadı."));
    }

    private void notify(int studentId, String title, String message) {
        notificationDao.insert(new Notification(studentId, title, message));
    }
}
