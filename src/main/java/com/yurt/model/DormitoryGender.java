package com.yurt.model;

/** Binanın kabul ettiği öğrenci cinsiyeti. İsimler dormitories.gender ENUM değerleriyle aynıdır. */
public enum DormitoryGender {
    FEMALE("Kız"),
    MALE("Erkek"),
    MIXED("Karma");

    private final String displayName;

    DormitoryGender(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Bu binaya verilen cinsiyetteki öğrencinin yerleştirilip yerleştirilemeyeceğini söyler. */
    public boolean accepts(Gender gender) {
        return switch (this) {
            case MIXED -> true;
            case FEMALE -> gender == Gender.FEMALE;
            case MALE -> gender == Gender.MALE;
        };
    }
}
