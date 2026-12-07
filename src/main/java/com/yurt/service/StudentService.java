package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.LeaveRequestDao;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.factory.UserFactory;
import com.yurt.model.Gender;
import com.yurt.model.LeaveRequest;
import com.yurt.model.Placement;
import com.yurt.model.Role;
import com.yurt.model.Student;
import com.yurt.security.PasswordHasher;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Öğrenci kaydı ve hesap yönetimi (yalnızca personel). */
public class StudentService {


    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_users_username", "Bu kullanıcı adı başka bir hesapta kullanılıyor.",
            "uq_users_email", "Bu e-posta adresi başka bir kullanıcıya ait.",
            "uq_students_no", "Bu öğrenci numarası başka bir öğrenciye ait.",
            "fk_placements_student", "Yerleşim geçmişi olan öğrenci silinemez. Bunun yerine hesabı pasifleştirin.");

    /** Formdan gelen öğrenci bilgileri. */
    public record StudentData(String username, String firstName, String lastName, String email, String phone,
                              String studentNo, String department, int classYear, Gender gender,
                              LocalDate birthDate, String address) {

        /** Adressiz kısayol (adres isteğe bağlıdır). */
        public StudentData(String username, String firstName, String lastName, String email, String phone,
                           String studentNo, String department, int classYear, Gender gender, LocalDate birthDate) {
            this(username, firstName, lastName, email, phone, studentNo, department, classYear, gender, birthDate, null);
        }
    }

    /**
     * Personel için öğrenci detayı.
     *
     * @param student         öğrenci
     * @param activePlacement şu anki yerleşimi (yoksa boş)
     * @param placements      tüm yerleşim geçmişi (yeniden eskiye)
     * @param leaveRequests   tüm izin talepleri (yeniden eskiye)
     */
    public record StudentDetail(Student student, Optional<Placement> activePlacement,
                                List<Placement> placements, List<LeaveRequest> leaveRequests) {
    }

    /** Listede gösterilecek öğrenci ve (varsa) kaldığı oda. */
    public record StudentSummary(Student student, String roomLabel) {
        public boolean isPlaced() {
            return roomLabel != null;
        }
    }

    private final UserDao userDao;
    private final PlacementDao placementDao;
    private final LeaveRequestDao leaveRequestDao;

    public StudentService() {
        this(new UserDao(), new PlacementDao(), new LeaveRequestDao());
    }

    public StudentService(UserDao userDao, PlacementDao placementDao) {
        this(userDao, placementDao, new LeaveRequestDao());
    }

    public StudentService(UserDao userDao, PlacementDao placementDao, LeaveRequestDao leaveRequestDao) {
        this.userDao = userDao;
        this.placementDao = placementDao;
        this.leaveRequestDao = leaveRequestDao;
    }

    /** Öğrencinin bilgileri, oda geçmişi ve izin geçmişi (yalnızca personel). */
    public StudentDetail getDetail(int studentId) {
        Authorization.requireStaff();
        Student s = findStudent(studentId);
        return new StudentDetail(s, placementDao.findActiveByStudent(studentId),
                placementDao.findByStudent(studentId), leaveRequestDao.findByStudent(studentId));
    }

    /** Tüm öğrenciler (pasifler dahil) ve aktif odaları. */
    public List<StudentSummary> getStudents() {
        Authorization.requireStaff();
        Map<Integer, String> rooms = placementDao.findActive().stream()
                .collect(Collectors.toMap(Placement::getStudentId, Placement::getRoomLabel));
        return userDao.findByRole(Role.STUDENT).stream()
                .map(Student.class::cast)
                .map(s -> new StudentSummary(s, rooms.get(s.getId())))
                .toList();
    }

    /** Yeni öğrenci hesabı oluşturur (Factory deseni ile nesne üretilir). */
    public Student create(StudentData data, String initialPassword) {
        Authorization.requireStaff();
        validate(data);
        validatePassword(initialPassword);

        Student s = (Student) UserFactory.create(Role.STUDENT);
        apply(s, data);
        s.setPasswordHash(PasswordHasher.hash(initialPassword));
        s.setActive(true);
        return withConstraintMessages(() -> (Student) userDao.insert(s));
    }

    /**
     * Yeni öğrenci kaydı ve (roomId verilmişse) aynı transaction içinde odaya yerleştirme.
     * Yerleştirme kurallarından biri sağlanmazsa (oda dolu, cinsiyet uyumsuz vb.) kayıt da oluşturulmaz.
     */
    public Student createAndPlace(StudentData data, String initialPassword, Integer roomId) {
        Authorization.requireStaff();
        if (roomId == null) {
            return create(data, initialPassword);
        }
        return TransactionManager.inTransaction(() -> {
            Student s = create(data, initialPassword);
            new PlacementService().placeStudent(s, roomId);
            return s;
        });
    }

    /** Öğrenci bilgilerini günceller (şifre ve aktiflik bu işlemle değişmez). */
    public void update(int studentId, StudentData data) {
        Authorization.requireStaff();
        validate(data);
        withConstraintMessages(() -> TransactionManager.inTransaction(() -> {
            Student s = findStudent(studentId);
            apply(s, data);
            userDao.update(s);
            return null;
        }));
    }

    /** Personelin belirlediği yeni şifreyi atar. */
    public void resetPassword(int studentId, String newPassword) {
        Authorization.requireStaff();
        validatePassword(newPassword);
        findStudent(studentId);
        userDao.updatePassword(studentId, PasswordHasher.hash(newPassword));
    }

    /**
     * Hesabı aktifleştirir veya pasifleştirir. Pasif hesap sisteme giriş yapamaz.
     * Kural: Yurtta kalan (aktif yerleşimi olan) öğrenci pasifleştirilemez.
     */
    public void setActive(int studentId, boolean active) {
        Authorization.requireStaff();
        Student s = findStudent(studentId);
        if (!active) {
            placementDao.findActiveByStudent(studentId).ifPresent(p -> {
                throw new BusinessRuleException(s.getFullName() + " şu anda " + p.getRoomLabel()
                        + " odasında kalıyor. Hesap pasifleştirilmeden önce yerleşimi sonlandırılmalıdır.");
            });
        }
        userDao.setActive(studentId, active);
    }

    /**
     * Öğrenciyi kalıcı olarak siler (izin talepleri ve bildirimleri de silinir).
     * Kural: Yerleşim geçmişi olan öğrenci silinemez; geçmiş kayıtlar korunur, bunun yerine hesap pasifleştirilir.
     */
    public void delete(int studentId) {
        Authorization.requireStaff();
        Student s = findStudent(studentId);
        if (!placementDao.findByStudent(studentId).isEmpty()) {
            throw new BusinessRuleException(s.getFullName() + " adlı öğrencinin yerleşim geçmişi var; kayıt silinemez. "
                    + "Geçmiş kayıtların korunması için bunun yerine hesabı pasifleştirin.");
        }
        withConstraintMessages(() -> userDao.deleteById(studentId));
    }

    // ------------------------------------------------------------------

    private Student findStudent(int studentId) {
        return userDao.findById(studentId)
                .filter(Student.class::isInstance)
                .map(Student.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Öğrenci bulunamadı."));
    }

    private static void apply(Student s, StudentData d) {
        s.setUsername(d.username().trim());
        s.setFirstName(d.firstName().trim());
        s.setLastName(d.lastName().trim());
        s.setEmail(AccountRules.email(d.email()));
        s.setPhone(AccountRules.optional(d.phone()));
        s.setAddress(AccountRules.optional(d.address()));
        s.setStudentNo(d.studentNo().trim());
        s.setDepartment(d.department().trim());
        s.setClassYear(d.classYear());
        s.setGender(d.gender());
        s.setBirthDate(d.birthDate());
    }

    private static void validate(StudentData d) {
        AccountRules.validateUsername(d.username());
        require(d.firstName(), "Ad");
        maxLength(d.firstName(), 50, "Ad");
        require(d.lastName(), "Soyad");
        maxLength(d.lastName(), 50, "Soyad");
        AccountRules.validate(d.email(), d.phone(), d.address());
        require(d.studentNo(), "Öğrenci numarası");
        maxLength(d.studentNo(), 20, "Öğrenci numarası");
        require(d.department(), "Bölüm");
        maxLength(d.department(), 100, "Bölüm");
        if (d.classYear() < 1 || d.classYear() > 7) {
            throw new BusinessRuleException("Sınıf 1 ile 7 arasında olmalıdır.");
        }
        if (d.gender() == null) {
            throw new BusinessRuleException("Cinsiyet seçilmelidir.");
        }
        if (d.birthDate() != null && !d.birthDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Doğum tarihi bugünden önce olmalıdır.");
        }
    }

    private static void validatePassword(String password) {
        PasswordPolicy.validate(password);
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field + " boş bırakılamaz.");
        }
    }

    private static void maxLength(String value, int max, String field) {
        if (value.trim().length() > max) {
            throw new BusinessRuleException(field + " en fazla " + max + " karakter olabilir.");
        }
    }

    private static <T> T withConstraintMessages(java.util.function.Supplier<T> action) {
        try {
            return action.get();
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }
}
