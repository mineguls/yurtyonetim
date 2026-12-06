package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.factory.UserFactory;
import com.yurt.model.Gender;
import com.yurt.model.Placement;
import com.yurt.model.Role;
import com.yurt.model.Student;
import com.yurt.security.PasswordHasher;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Öğrenci kaydı ve hesap yönetimi (yalnızca personel). */
public class StudentService {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern PHONE = Pattern.compile("[0-9 +()-]{7,20}");

    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_users_username", "Bu kullanıcı adı başka bir hesapta kullanılıyor.",
            "uq_users_email", "Bu e-posta adresi başka bir kullanıcıya ait.",
            "uq_students_no", "Bu öğrenci numarası başka bir öğrenciye ait.");

    /** Formdan gelen öğrenci bilgileri. */
    public record StudentData(String username, String firstName, String lastName, String email, String phone,
                              String studentNo, String department, int classYear, Gender gender,
                              LocalDate birthDate) {
    }

    /** Listede gösterilecek öğrenci ve (varsa) kaldığı oda. */
    public record StudentSummary(Student student, String roomLabel) {
        public boolean isPlaced() {
            return roomLabel != null;
        }
    }

    private final UserDao userDao;
    private final PlacementDao placementDao;

    public StudentService() {
        this(new UserDao(), new PlacementDao());
    }

    public StudentService(UserDao userDao, PlacementDao placementDao) {
        this.userDao = userDao;
        this.placementDao = placementDao;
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
        s.setEmail(d.email().trim().toLowerCase(java.util.Locale.ROOT));
        s.setPhone(d.phone() == null || d.phone().isBlank() ? null : d.phone().trim());
        s.setStudentNo(d.studentNo().trim());
        s.setDepartment(d.department().trim());
        s.setClassYear(d.classYear());
        s.setGender(d.gender());
        s.setBirthDate(d.birthDate());
    }

    private static void validate(StudentData d) {
        require(d.username(), "Kullanıcı adı");
        if (!USERNAME.matcher(d.username().trim()).matches()) {
            throw new BusinessRuleException("Kullanıcı adı 3-50 karakter olmalı; yalnızca harf, rakam, nokta, alt çizgi ve tire içerebilir (Türkçe karakter kullanılamaz).");
        }
        require(d.firstName(), "Ad");
        maxLength(d.firstName(), 50, "Ad");
        require(d.lastName(), "Soyad");
        maxLength(d.lastName(), 50, "Soyad");
        require(d.email(), "E-posta");
        maxLength(d.email(), 100, "E-posta");
        if (!EMAIL.matcher(d.email().trim()).matches()) {
            throw new BusinessRuleException("Geçerli bir e-posta adresi yazın (örn. ad.soyad@ogr.edu.tr).");
        }
        if (d.phone() != null && !d.phone().isBlank() && !PHONE.matcher(d.phone().trim()).matches()) {
            throw new BusinessRuleException("Telefon numarası 7-20 karakter olmalı ve yalnızca rakam, boşluk, +, -, ( ) içermelidir.");
        }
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
