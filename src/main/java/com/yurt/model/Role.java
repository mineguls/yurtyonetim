package com.yurt.model;

/** Kullanıcı rolleri. İsimler veritabanındaki users.role ENUM değerleriyle birebir aynıdır. */
public enum Role {
    STUDENT("Öğrenci"),
    STAFF("Personel");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    /** Arayüzde gösterilecek Türkçe ad. */
    public String getDisplayName() {
        return displayName;
    }
}
