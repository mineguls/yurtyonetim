package com.yurt.model;

/** İzin talebi durumu. İsimler leave_requests.status ENUM değerleriyle aynıdır. */
public enum LeaveStatus {
    PENDING("Beklemede"),
    APPROVED("Onaylandı"),
    REJECTED("Reddedildi"),
    CANCELLED("İptal Edildi");

    private final String displayName;

    LeaveStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
