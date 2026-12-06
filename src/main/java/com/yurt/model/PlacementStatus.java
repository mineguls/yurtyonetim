package com.yurt.model;

/** Yerleşim durumu. İsimler placements.status ENUM değerleriyle aynıdır. */
public enum PlacementStatus {
    ACTIVE("Aktif"),
    ENDED("Sonlandı");

    private final String displayName;

    PlacementStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
