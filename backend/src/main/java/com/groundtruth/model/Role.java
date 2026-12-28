package com.groundtruth.model;

public enum Role {
    CITIZEN,
    REVIEWER,
    CITY_ADMIN,
    PLATFORM_ADMIN;

    public boolean isAuthority() {
        return this == REVIEWER || this == CITY_ADMIN || this == PLATFORM_ADMIN;
    }

    public boolean isAdmin() {
        return this == CITY_ADMIN || this == PLATFORM_ADMIN;
    }
}
