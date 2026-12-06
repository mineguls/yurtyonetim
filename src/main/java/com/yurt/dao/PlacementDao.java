package com.yurt.dao;

import com.yurt.model.Gender;
import com.yurt.model.Placement;
import com.yurt.model.PlacementStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Yerleşim kayıtları için DAO. Kayıtlar öğrenci, bina ve oda bilgileriyle birlikte okunur. */
public class PlacementDao extends BaseDao<Placement> {

    private static final String SELECT_BASE = """
            SELECT p.id, p.student_id, p.room_id, p.start_date, p.end_date, p.status,
                   p.created_by, p.created_at,
                   CONCAT(u.first_name, ' ', u.last_name) AS student_name, s.student_no,
                   d.name AS dormitory_name, r.room_number
            FROM placements p
            JOIN students s    ON s.user_id = p.student_id
            JOIN users u       ON u.id = p.student_id
            JOIN rooms r       ON r.id = p.room_id
            JOIN dormitories d ON d.id = r.dormitory_id
            """;

    @Override
    public Optional<Placement> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE p.id = ?", id);
    }

    /** Yerleşimi okur ve transaction sonuna kadar kilitler (aynı kaydın iki kez taşınmasını önler). */
    public Optional<Placement> findByIdForUpdate(int id) {
        return queryOne(SELECT_BASE + " WHERE p.id = ? FOR UPDATE OF p", id);
    }

    @Override
    public List<Placement> findAll() {
        return queryList(SELECT_BASE + " ORDER BY p.start_date DESC, p.id DESC");
    }

    /** Tüm aktif yerleşimler (bina ve oda sırasına göre). */
    public List<Placement> findActive() {
        return queryList(SELECT_BASE + " WHERE p.status = 'ACTIVE' ORDER BY d.name, r.room_number, student_name");
    }

    /** Öğrencinin aktif yerleşimi (en fazla bir tane olabilir; veritabanı UNIQUE ile garanti eder). */
    public Optional<Placement> findActiveByStudent(int studentId) {
        return queryOne(SELECT_BASE + " WHERE p.student_id = ? AND p.status = 'ACTIVE'", studentId);
    }

    /** Öğrencinin tüm yerleşim geçmişi. */
    public List<Placement> findByStudent(int studentId) {
        return queryList(SELECT_BASE + " WHERE p.student_id = ? ORDER BY p.start_date DESC", studentId);
    }

    public int countActiveByRoom(int roomId) {
        return queryInt("SELECT COUNT(*) FROM placements WHERE room_id = ? AND status = 'ACTIVE'", roomId);
    }

    /** Odanın tüm yerleşim kayıtlarının (geçmiş dahil) sayısı. */
    public int countByRoom(int roomId) {
        return queryInt("SELECT COUNT(*) FROM placements WHERE room_id = ?", roomId);
    }

    /**
     * Binada aktif olarak kalan ve cinsiyeti verilen cinsiyetten farklı olan öğrenci sayısı.
     * Bina türü değiştirilirken mevcut öğrencilerle uyumu kontrol etmek için kullanılır.
     */
    public int countActiveInDormitoryWithGenderOtherThan(int dormitoryId, Gender gender) {
        return queryInt("""
                SELECT COUNT(*) FROM placements p
                JOIN rooms r    ON r.id = p.room_id
                JOIN students s ON s.user_id = p.student_id
                WHERE r.dormitory_id = ? AND p.status = 'ACTIVE' AND s.gender <> ?
                """, dormitoryId, gender);
    }

    @Override
    public Placement insert(Placement p) {
        // active_student_id üretilmiş sütundur, INSERT'e yazılmaz
        int id = executeInsert("""
                INSERT INTO placements (student_id, room_id, start_date, end_date, status, created_by)
                VALUES (?, ?, ?, ?, ?, ?)
                """, p.getStudentId(), p.getRoomId(), p.getStartDate(), p.getEndDate(), p.getStatus(), p.getCreatedBy());
        p.setId(id);
        return p;
    }

    @Override
    public boolean update(Placement p) {
        return executeUpdate("""
                UPDATE placements SET student_id = ?, room_id = ?, start_date = ?, end_date = ?, status = ?
                WHERE id = ?
                """, p.getStudentId(), p.getRoomId(), p.getStartDate(), p.getEndDate(), p.getStatus(), p.getId()) > 0;
    }

    /** Aktif yerleşimi verilen tarihle sonlandırır. */
    public boolean end(int placementId, LocalDate endDate) {
        return executeUpdate("UPDATE placements SET status = ?, end_date = ? WHERE id = ? AND status = 'ACTIVE'",
                PlacementStatus.ENDED, endDate, placementId) > 0;
    }

    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM placements WHERE id = ?", id) > 0;
    }

    @Override
    protected Placement mapRow(ResultSet rs) throws SQLException {
        Placement p = new Placement();
        p.setId(rs.getInt("id"));
        p.setStudentId(rs.getInt("student_id"));
        p.setRoomId(rs.getInt("room_id"));
        p.setStartDate(getLocalDate(rs, "start_date"));
        p.setEndDate(getLocalDate(rs, "end_date"));
        p.setStatus(PlacementStatus.valueOf(rs.getString("status")));
        p.setCreatedBy(getNullableInt(rs, "created_by"));
        p.setCreatedAt(getLocalDateTime(rs, "created_at"));
        p.setStudentName(rs.getString("student_name"));
        p.setStudentNo(rs.getString("student_no"));
        p.setDormitoryName(rs.getString("dormitory_name"));
        p.setRoomNumber(rs.getString("room_number"));
        return p;
    }
}
