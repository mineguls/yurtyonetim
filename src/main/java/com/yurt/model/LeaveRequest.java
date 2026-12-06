package com.yurt.model;

import com.yurt.model.state.LeaveRequestState;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Öğrenci izin talebi. leave_requests tablosuna karşılık gelir.
 * <p>
 * State deseni: Onaylama, reddetme ve iptal işlemleri talebin o anki durum nesnesine
 * ({@link LeaveRequestState}) devredilir. Hangi geçişin geçerli olduğuna durum sınıfı karar verir;
 * böylece bu sınıfta durum kontrolü yapan if/switch blokları bulunmaz.
 */
public class LeaveRequest {

    private Integer id;
    private int studentId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String destination;
    private String reason;
    private LeaveStatus status = LeaveStatus.PENDING;
    private Integer reviewedBy;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;

    // --- JOIN ile gelen yardımcı alanlar ---
    private String studentName;
    private String studentNo;
    private String reviewerName;

    /** Talebin mevcut durumuna karşılık gelen durum nesnesi. */
    public LeaveRequestState getState() {
        return LeaveRequestState.of(status);
    }

    // --- Durum geçişleri (State nesnesine devredilir) ---

    public void approve(int staffId, String note) {
        getState().approve(this, staffId, note);
    }

    public void reject(int staffId, String note) {
        getState().reject(this, staffId, note);
    }

    public void cancel() {
        getState().cancel(this);
    }

    public boolean canApprove() {
        return getState().canApprove(this);
    }

    public boolean canReject() {
        return getState().canReject(this);
    }

    public boolean canCancel() {
        return getState().canCancel(this);
    }

    /** İzin süresi (başlangıç ve bitiş günleri dahil). */
    public long getDayCount() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    // --- Getter / Setter ---
    // Not: status/reviewedBy/reviewNote/reviewedAt alanları yalnızca durum sınıfları
    // ve DAO tarafından değiştirilmelidir.

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public int getStudentId() { return studentId; }
    public void setStudentId(int studentId) { this.studentId = studentId; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public LeaveStatus getStatus() { return status; }
    public void setStatus(LeaveStatus status) { this.status = status; }

    public Integer getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Integer reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }

    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
}
