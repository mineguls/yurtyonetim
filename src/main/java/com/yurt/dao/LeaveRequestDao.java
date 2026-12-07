package com.yurt.dao;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** İzin talepleri için DAO. Kayıtlar öğrenci ve değerlendiren personel adlarıyla okunur. */
public class LeaveRequestDao extends BaseDao<LeaveRequest> {

    private static final String SELECT_BASE = """
            SELECT lr.id, lr.student_id, lr.start_date, lr.end_date, lr.destination, lr.reason,
                   lr.status, lr.reviewed_by, lr.review_note, lr.created_at, lr.reviewed_at,
                   CONCAT(u.first_name, ' ', u.last_name)   AS student_name, s.student_no,
                   CONCAT(ru.first_name, ' ', ru.last_name) AS reviewer_name
            FROM leave_requests lr
            JOIN students s  ON s.user_id = lr.student_id
            JOIN users u     ON u.id = lr.student_id
            LEFT JOIN users ru ON ru.id = lr.reviewed_by
            """;

    private static final String ORDER = " ORDER BY lr.created_at DESC, lr.id DESC";

    @Override
    public Optional<LeaveRequest> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE lr.id = ?", id);
    }

    /** Talebi okur ve transaction sonuna kadar kilitler (aynı talebin iki kez değerlendirilmesini önler). */
    public Optional<LeaveRequest> findByIdForUpdate(int id) {
        return queryOne(SELECT_BASE + " WHERE lr.id = ? FOR UPDATE OF lr", id);
    }

    @Override
    public List<LeaveRequest> findAll() {
        return queryList(SELECT_BASE + ORDER);
    }

    public List<LeaveRequest> findByStudent(int studentId) {
        return queryList(SELECT_BASE + " WHERE lr.student_id = ?" + ORDER, studentId);
    }

    public List<LeaveRequest> findByStatus(LeaveStatus status) {
        return queryList(SELECT_BASE + " WHERE lr.status = ?" + ORDER, status);
    }

    /** Onaylı izni verilen tarih aralığıyla (en az bir gün) çakışan talepler; başlangıç tarihine göre sıralı. */
    public List<LeaveRequest> findApprovedOverlapping(LocalDate from, LocalDate to) {
        return queryList(SELECT_BASE + """
                 WHERE lr.status = 'APPROVED' AND lr.start_date <= ? AND lr.end_date >= ?
                 ORDER BY lr.start_date, student_name
                """, to, from);
    }

    /** Verilen gün izinli olan (onaylı izni o günü kapsayan) öğrenci sayısı. */
    public int countOnLeave(LocalDate day) {
        return queryInt("""
                SELECT COUNT(DISTINCT student_id) FROM leave_requests
                WHERE status = 'APPROVED' AND start_date <= ? AND end_date >= ?
                """, day, day);
    }

    /** Öğrencinin verilen tarih aralığıyla çakışan bekleyen/onaylı talep sayısı. */
    public int countOverlapping(int studentId, LocalDate start, LocalDate end) {
        return queryInt("""
                SELECT COUNT(*) FROM leave_requests
                WHERE student_id = ? AND status IN ('PENDING', 'APPROVED')
                  AND start_date <= ? AND end_date >= ?
                """, studentId, end, start);
    }

    @Override
    public LeaveRequest insert(LeaveRequest r) {
        int id = executeInsert("""
                INSERT INTO leave_requests (student_id, start_date, end_date, destination, reason, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """, r.getStudentId(), r.getStartDate(), r.getEndDate(), r.getDestination(), r.getReason(), r.getStatus());
        r.setId(id);
        return r;
    }

    /** Durum geçişinden sonra durum ve değerlendirme alanlarını kaydeder. */
    @Override
    public boolean update(LeaveRequest r) {
        return executeUpdate("""
                UPDATE leave_requests
                SET start_date = ?, end_date = ?, destination = ?, reason = ?,
                    status = ?, reviewed_by = ?, review_note = ?, reviewed_at = ?
                WHERE id = ?
                """, r.getStartDate(), r.getEndDate(), r.getDestination(), r.getReason(),
                r.getStatus(), r.getReviewedBy(), r.getReviewNote(), r.getReviewedAt(), r.getId()) > 0;
    }

    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM leave_requests WHERE id = ?", id) > 0;
    }

    @Override
    protected LeaveRequest mapRow(ResultSet rs) throws SQLException {
        LeaveRequest r = new LeaveRequest();
        r.setId(rs.getInt("id"));
        r.setStudentId(rs.getInt("student_id"));
        r.setStartDate(getLocalDate(rs, "start_date"));
        r.setEndDate(getLocalDate(rs, "end_date"));
        r.setDestination(rs.getString("destination"));
        r.setReason(rs.getString("reason"));
        r.setStatus(LeaveStatus.valueOf(rs.getString("status")));
        r.setReviewedBy(getNullableInt(rs, "reviewed_by"));
        r.setReviewNote(rs.getString("review_note"));
        r.setCreatedAt(getLocalDateTime(rs, "created_at"));
        r.setReviewedAt(getLocalDateTime(rs, "reviewed_at"));
        r.setStudentName(rs.getString("student_name"));
        r.setStudentNo(rs.getString("student_no"));
        r.setReviewerName(rs.getString("reviewer_name"));
        return r;
    }
}
