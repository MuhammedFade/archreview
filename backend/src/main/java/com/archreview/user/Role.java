package com.archreview.user;

public enum Role {
    SUBMITTER,
    REVIEWER,
    ADMIN;

    public boolean isStaff() {
        return this == REVIEWER || this == ADMIN;
    }
}
