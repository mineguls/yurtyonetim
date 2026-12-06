package com.yurt.model.state;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;

import java.time.LocalDate;

/** Onaylandı: yalnızca izin henüz başlamadıysa öğrenci tarafından iptal edilebilir. */
public final class ApprovedState implements LeaveRequestState {

    static final ApprovedState INSTANCE = new ApprovedState();

    private ApprovedState() {
    }

    @Override
    public LeaveStatus getStatus() {
        return LeaveStatus.APPROVED;
    }

    @Override
    public void cancel(LeaveRequest request) {
        if (!canCancel(request)) {
            throw new InvalidStateTransitionException("Başlamış veya geçmiş bir izin iptal edilemez.");
        }
        request.setStatus(LeaveStatus.CANCELLED);
    }

    @Override
    public boolean canCancel(LeaveRequest request) {
        return request.getStartDate().isAfter(LocalDate.now());
    }
}
