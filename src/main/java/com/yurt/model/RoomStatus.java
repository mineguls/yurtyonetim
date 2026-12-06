package com.yurt.model;

/** Oda durumu. İsimler rooms.status ENUM değerleriyle aynıdır. */
public enum RoomStatus {
    AVAILABLE("Müsait"),
    MAINTENANCE("Bakımda"),
    CLOSED("Kapalı");

    private final String displayName;

    RoomStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
