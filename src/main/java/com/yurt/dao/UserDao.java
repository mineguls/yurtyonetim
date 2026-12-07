package com.yurt.dao;

import com.yurt.factory.UserFactory;
import com.yurt.model.Gender;
import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

/**
 * Kullanıcı DAO'su. users tablosunu students/staff tablolarıyla birleştirerek
 * doğru alt sınıf nesnesini ({@link Student} veya {@link Staff}) üretir.
 */
public class UserDao extends BaseDao<User> {

    private static final String SELECT_BASE = """
            SELECT u.id, u.username, u.password_hash, u.role, u.first_name, u.last_name,
                   u.email, u.phone, u.address, u.is_active, u.created_at,
                   s.student_no, s.department, s.class_year, s.gender, s.birth_date,
                   st.employee_no, st.title, st.dormitory_id
            FROM users u
            LEFT JOIN students s ON s.user_id = u.id
            LEFT JOIN staff st   ON st.user_id = u.id
            """;

    @Override
    public Optional<User> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE u.id = ?", id);
    }

    /** Giriş işlemi için kullanıcı adına göre arama yapar. */
    public Optional<User> findByUsername(String username) {
        return queryOne(SELECT_BASE + " WHERE u.username = ?", username);
    }

    /** Giriş için e-posta adresine göre arama (e-postalar küçük harfle saklanır). */
    public Optional<User> findByEmail(String email) {
        return queryOne(SELECT_BASE + " WHERE u.email = ?", email.toLowerCase(java.util.Locale.ROOT));
    }

    /** Giriş için öğrenci numarasına göre arama. */
    public Optional<User> findByStudentNo(String studentNo) {
        return queryOne(SELECT_BASE + " WHERE s.student_no = ?", studentNo);
    }

    /** Kullanıcının kendi güncelleyebildiği iletişim bilgilerini yazar. */
    public boolean updateContact(int userId, String email, String phone, String address) {
        return executeUpdate("UPDATE users SET email = ?, phone = ?, address = ? WHERE id = ?",
                email, phone, address, userId) > 0;
    }

    @Override
    public List<User> findAll() {
        return queryList(SELECT_BASE + " ORDER BY u.last_name, u.first_name");
    }

    /** Verilen roldeki tüm kullanıcılar (pasifler dahil). */
    public List<User> findByRole(com.yurt.model.Role role) {
        return queryList(SELECT_BASE + " WHERE u.role = ? ORDER BY u.last_name, u.first_name", role);
    }

    /** Hesabı aktifleştirir veya pasifleştirir. */
    public boolean setActive(int userId, boolean active) {
        return executeUpdate("UPDATE users SET is_active = ? WHERE id = ?", active, userId) > 0;
    }

    /** Şifre hash'ini günceller. */
    public boolean updatePassword(int userId, String passwordHash) {
        return executeUpdate("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, userId) > 0;
    }

    /** Verilen roldeki, hesabı aktif kullanıcılar (örn. tüm personele bildirim göndermek için). */
    public List<User> findActiveByRole(com.yurt.model.Role role) {
        return queryList(SELECT_BASE + " WHERE u.role = ? AND u.is_active = TRUE ORDER BY u.id", role);
    }

    /** Aktif yerleşimi olmayan, hesabı aktif öğrenciler (yerleştirme ekranı için). */
    public List<Student> findStudentsWithoutActivePlacement() {
        return queryList(SELECT_BASE + """
                 WHERE u.role = 'STUDENT' AND u.is_active = TRUE
                   AND NOT EXISTS (SELECT 1 FROM placements p
                                    WHERE p.student_id = u.id AND p.status = 'ACTIVE')
                 ORDER BY s.student_no
                """).stream()
                .map(Student.class::cast)
                .toList();
    }

    /** Odada aktif olarak kalan öğrenciler; verilen öğrenci hariç (oda arkadaşları). */
    public List<Student> findRoommates(int roomId, int excludeStudentId) {
        return queryList(SELECT_BASE + """
                 JOIN placements p ON p.student_id = u.id AND p.status = 'ACTIVE'
                 WHERE p.room_id = ? AND u.id <> ?
                 ORDER BY u.first_name, u.last_name
                """, roomId, excludeStudentId).stream()
                .map(Student.class::cast)
                .toList();
    }

    @Override
    public User insert(User user) {
        return inTransaction(() -> {
            int id = executeInsert("""
                    INSERT INTO users (username, password_hash, role, first_name, last_name, email, phone, address, is_active)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    user.getUsername(), user.getPasswordHash(), user.getRole(), user.getFirstName(),
                    user.getLastName(), user.getEmail(), user.getPhone(), user.getAddress(), user.isActive());
            user.setId(id);

            switch (user) {
                case Student s -> executeUpdate("""
                        INSERT INTO students (user_id, student_no, department, class_year, gender, birth_date)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """, id, s.getStudentNo(), s.getDepartment(), s.getClassYear(), s.getGender(), s.getBirthDate());
                case Staff st -> executeUpdate("""
                        INSERT INTO staff (user_id, employee_no, title, dormitory_id)
                        VALUES (?, ?, ?, ?)
                        """, id, st.getEmployeeNo(), st.getTitle(), st.getDormitoryId());
                default -> throw new DaoException("Desteklenmeyen kullanıcı türü: " + user.getClass().getName());
            }
            return user;
        });
    }

    @Override
    public boolean update(User user) {
        if (user.getId() == null) {
            throw new DaoException("Güncellenecek kullanıcının id değeri yok.");
        }
        return inTransaction(() -> {
            int rows = executeUpdate("""
                    UPDATE users SET username = ?, password_hash = ?, first_name = ?, last_name = ?,
                                     email = ?, phone = ?, address = ?, is_active = ?
                    WHERE id = ?
                    """,
                    user.getUsername(), user.getPasswordHash(), user.getFirstName(), user.getLastName(),
                    user.getEmail(), user.getPhone(), user.getAddress(), user.isActive(), user.getId());

            switch (user) {
                case Student s -> executeUpdate("""
                        UPDATE students SET student_no = ?, department = ?, class_year = ?, gender = ?, birth_date = ?
                        WHERE user_id = ?
                        """, s.getStudentNo(), s.getDepartment(), s.getClassYear(), s.getGender(), s.getBirthDate(), s.getId());
                case Staff st -> executeUpdate("""
                        UPDATE staff SET employee_no = ?, title = ?, dormitory_id = ?
                        WHERE user_id = ?
                        """, st.getEmployeeNo(), st.getTitle(), st.getDormitoryId(), st.getId());
                default -> throw new DaoException("Desteklenmeyen kullanıcı türü: " + user.getClass().getName());
            }
            return rows > 0;
        });
    }

    /**
     * Kullanıcıyı siler (students/staff satırı CASCADE ile silinir).
     * Öğrencinin yerleşim kaydı varsa FK (RESTRICT) nedeniyle hata verir;
     * bu durumda silmek yerine pasifleştirmek (is_active = false) tercih edilmelidir.
     */
    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM users WHERE id = ?", id) > 0;
    }

    @Override
    protected User mapRow(ResultSet rs) throws SQLException {
        User user = UserFactory.create(rs.getString("role"));

        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setFirstName(rs.getString("first_name"));
        user.setLastName(rs.getString("last_name"));
        user.setEmail(rs.getString("email"));
        user.setPhone(rs.getString("phone"));
        user.setAddress(rs.getString("address"));
        user.setActive(rs.getBoolean("is_active"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        user.setCreatedAt(createdAt != null ? createdAt.toLocalDateTime() : null);

        // Alt sınıfa özgü alanları doldur
        switch (user) {
            case Student s -> {
                s.setStudentNo(rs.getString("student_no"));
                s.setDepartment(rs.getString("department"));
                s.setClassYear(rs.getInt("class_year"));
                String gender = rs.getString("gender");
                s.setGender(gender != null ? Gender.valueOf(gender) : null);
                Date birth = rs.getDate("birth_date");
                s.setBirthDate(birth != null ? birth.toLocalDate() : null);
            }
            case Staff st -> {
                st.setEmployeeNo(rs.getString("employee_no"));
                st.setTitle(rs.getString("title"));
                st.setDormitoryId(getNullableInt(rs, "dormitory_id"));
            }
            default -> { /* Ek alan yok */ }
        }
        return user;
    }
}
