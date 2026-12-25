package com.onlineexam.platform.entity;

public enum UserRole {
    STUDENT("Sinh viên"),
    ADMIN("Quản trị viên"),
    LECTURER("Giảng viên");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
