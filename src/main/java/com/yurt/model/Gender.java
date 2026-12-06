package com.yurt.model;

/** Öğrenci cinsiyeti. İsimler students.gender ENUM değerleriyle aynıdır. */
public enum Gender {
    FEMALE("Kadın"),
    MALE("Erkek");

    private final String displayName;

    Gender(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
