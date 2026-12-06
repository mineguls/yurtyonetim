package com.yurt.model.state;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;

/**
 * İzin talebi durumlarının ortak arayüzü (State deseni).
 * <p>
 * Varsayılan uygulamalar işlemi reddeder; her somut durum yalnızca kendisinde
 * geçerli olan geçişleri geçersiz kılar (override eder).
 */
public interface LeaveRequestState {

    LeaveStatus getStatus();

    default void approve(LeaveRequest request, int staffId, String note) {
        throw notAllowed("onaylanamaz");
    }

    default void reject(LeaveRequest request, int staffId, String note) {
        throw notAllowed("reddedilemez");
    }

    default void cancel(LeaveRequest request) {
        throw notAllowed("iptal edilemez");
    }

    default boolean canApprove(LeaveRequest request) {
        return false;
    }

    default boolean canReject(LeaveRequest request) {
        return false;
    }

    default boolean canCancel(LeaveRequest request) {
        return false;
    }

    private InvalidStateTransitionException notAllowed(String action) {
        return new InvalidStateTransitionException(
                "'" + getStatus().getDisplayName() + "' durumundaki izin talebi " + action + ".");
    }

    /** Durum koduna karşılık gelen (durumsuz, paylaşılan) durum nesnesini döndürür. */
    static LeaveRequestState of(LeaveStatus status) {
        return switch (status) {
            case PENDING -> PendingState.INSTANCE;
            case APPROVED -> ApprovedState.INSTANCE;
            case REJECTED -> RejectedState.INSTANCE;
            case CANCELLED -> CancelledState.INSTANCE;
        };
    }
}
