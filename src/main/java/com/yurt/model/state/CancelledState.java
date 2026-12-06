package com.yurt.model.state;

import com.yurt.model.LeaveStatus;

/** İptal Edildi: son durum, hiçbir geçişe izin verilmez. */
public final class CancelledState implements LeaveRequestState {

    static final CancelledState INSTANCE = new CancelledState();

    private CancelledState() {
    }

    @Override
    public LeaveStatus getStatus() {
        return LeaveStatus.CANCELLED;
    }
}
