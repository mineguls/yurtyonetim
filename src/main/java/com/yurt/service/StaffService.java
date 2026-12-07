package com.yurt.service;

import com.yurt.dao.DaoException;
import com.yurt.dao.DormitoryDao;
import com.yurt.dao.TransactionManager;
import com.yurt.dao.UserDao;
import com.yurt.factory.UserFactory;
import com.yurt.model.Role;
import com.yurt.model.Staff;
import com.yurt.security.PasswordHasher;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Personel hesapları yönetimi (yalnızca personel). Kurallar:
 * <ul>
 *   <li>Personel kendi hesabını silemez ve pasifleştiremez.</li>
 *   <li>Sistemde her zaman en az bir aktif personel kalmalıdır.</li>
 * </ul>
 * Silinen personelin yaptığı yerleştirme ve izin değerlendirmeleri korunur
 * (veritabanında ilgili alanlar ON DELETE SET NULL ile boşaltılır).
 */
public class StaffService {

    private static final Map<String, String> CONSTRAINTS = Map.of(
            "uq_users_username", "Bu kullanıcı adı başka bir hesapta kullanılıyor.",
            "uq_users_email", "Bu e-posta adresi başka bir kullanıcıya ait.",
            "uq_staff_employee_no", "Bu sicil numarası başka bir personele ait.");

    /** Formdan gelen personel bilgileri; dormitoryId null ise sorumlu bina yok. */
    public record StaffData(String username, String firstName, String lastName, String email, String phone,
                            String address, String employeeNo, String title, Integer dormitoryId) {
    }

    private final UserDao userDao;
    private final DormitoryDao dormitoryDao;

    public StaffService() {
        this(new UserDao(), new DormitoryDao());
    }

    public StaffService(UserDao userDao, DormitoryDao dormitoryDao) {
        this.userDao = userDao;
        this.dormitoryDao = dormitoryDao;
    }

    /** Tüm personel (pasifler dahil). */
    public List<Staff> getAll() {
        Authorization.requireStaff();
        return userDao.findByRole(Role.STAFF).stream().map(Staff.class::cast).toList();
    }

    /** Yeni personel hesabı oluşturur (Factory Method ile nesne üretilir). */
    public Staff create(StaffData data, String initialPassword) {
        Authorization.requireStaff();
        validate(data);
        PasswordPolicy.validate(initialPassword);
        Staff st = (Staff) UserFactory.create(Role.STAFF);
        apply(st, data);
        st.setPasswordHash(PasswordHasher.hash(initialPassword));
        return withConstraintMessages(() -> (Staff) userDao.insert(st));
    }

    /** Personel bilgilerini günceller (şifre ve aktiflik bu işlemle değişmez). */
    public void update(int staffId, StaffData data) {
        Authorization.requireStaff();
        validate(data);
        withConstraintMessages(() -> TransactionManager.inTransaction(() -> {
            Staff st = findStaff(staffId);
            apply(st, data);
            userDao.update(st);
            return null;
        }));
    }

    public void resetPassword(int staffId, String newPassword) {
        Authorization.requireStaff();
        PasswordPolicy.validate(newPassword);
        findStaff(staffId);
        userDao.updatePassword(staffId, PasswordHasher.hash(newPassword));
    }

    /** Hesabı aktifleştirir veya pasifleştirir. */
    public void setActive(int staffId, boolean active) {
        Staff me = Authorization.requireStaff();
        Staff st = findStaff(staffId);
        if (!active) {
            ensureNotSelfAndNotLast(me, st, "pasifleştiremezsiniz");
        }
        userDao.setActive(staffId, active);
    }

    /** Personel hesabını kalıcı olarak siler. */
    public void delete(int staffId) {
        Staff me = Authorization.requireStaff();
        Staff st = findStaff(staffId);
        ensureNotSelfAndNotLast(me, st, "silemezsiniz");
        withConstraintMessages(() -> userDao.deleteById(staffId));
    }

    // ------------------------------------------------------------------

    private void ensureNotSelfAndNotLast(Staff me, Staff target, String verb) {
        if (target.getId().equals(me.getId())) {
            throw new BusinessRuleException("Kendi hesabınızı " + verb + ".");
        }
        boolean lastActive = target.isActive()
                && userDao.findActiveByRole(Role.STAFF).stream().allMatch(u -> u.getId().equals(target.getId()));
        if (lastActive) {
            throw new BusinessRuleException("Sistemde en az bir aktif personel kalmalıdır.");
        }
    }

    private Staff findStaff(int staffId) {
        return userDao.findById(staffId)
                .filter(Staff.class::isInstance)
                .map(Staff.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Personel bulunamadı."));
    }

    private void validate(StaffData d) {
        AccountRules.validateUsername(d.username());
        require(d.firstName(), "Ad", 50);
        require(d.lastName(), "Soyad", 50);
        AccountRules.validate(d.email(), d.phone(), d.address());
        require(d.employeeNo(), "Sicil numarası", 20);
        require(d.title(), "Unvan", 100);
        if (d.dormitoryId() != null && dormitoryDao.findById(d.dormitoryId()).isEmpty()) {
            throw new BusinessRuleException("Seçilen bina bulunamadı.");
        }
    }

    private static void apply(Staff st, StaffData d) {
        st.setUsername(d.username().trim());
        st.setFirstName(d.firstName().trim());
        st.setLastName(d.lastName().trim());
        st.setEmail(AccountRules.email(d.email()));
        st.setPhone(AccountRules.optional(d.phone()));
        st.setAddress(AccountRules.optional(d.address()));
        st.setEmployeeNo(d.employeeNo().trim());
        st.setTitle(d.title().trim());
        st.setDormitoryId(d.dormitoryId());
    }

    private static void require(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field + " boş bırakılamaz.");
        }
        if (value.trim().length() > max) {
            throw new BusinessRuleException(field + " en fazla " + max + " karakter olabilir.");
        }
    }

    private static <T> T withConstraintMessages(Supplier<T> action) {
        try {
            return action.get();
        } catch (DaoException e) {
            throw DaoErrors.translate(e, CONSTRAINTS);
        }
    }
}
