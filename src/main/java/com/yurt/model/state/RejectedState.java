package com.yurt.model.state;

import com.yurt.model.LeaveStatus;

/** Reddedildi: son durum, hiçbir geçişe izin verilmez. */
public final class RejectedState implements LeaveRequestState {

    static final RejectedState INSTANCE = new RejectedState();

    private RejectedState() {
    }

    @Override
    public LeaveStatus getStatus() {
        return LeaveStatus.REJECTED;
    }
}
