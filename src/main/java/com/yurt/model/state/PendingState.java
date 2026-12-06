package com.yurt.model.state;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;

import java.time.LocalDateTime;

/** Beklemede: personel onaylayabilir veya reddedebilir, öğrenci iptal edebilir. */
public final class PendingState implements LeaveRequestState {

    static final PendingState INSTANCE = new PendingState();

    private PendingState() {
    }

    @Override
    public LeaveStatus getStatus() {
        return LeaveStatus.PENDING;
    }

    @Override
    public void approve(LeaveRequest request, int staffId, String note) {
        review(request, LeaveStatus.APPROVED, staffId, note);
    }

    @Override
    public void reject(LeaveRequest request, int staffId, String note) {
        review(request, LeaveStatus.REJECTED, staffId, note);
    }

    @Override
    public void cancel(LeaveRequest request) {
        request.setStatus(LeaveStatus.CANCELLED);
    }

    @Override
    public boolean canApprove(LeaveRequest request) {
        return true;
    }

    @Override
    public boolean canReject(LeaveRequest request) {
        return true;
    }

    @Override
    public boolean canCancel(LeaveRequest request) {
        return true;
    }

    private static void review(LeaveRequest request, LeaveStatus newStatus, int staffId, String note) {
        request.setStatus(newStatus);
        request.setReviewedBy(staffId);
        request.setReviewNote(note == null || note.isBlank() ? null : note.trim());
        request.setReviewedAt(LocalDateTime.now());
    }
}
