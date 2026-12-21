package com.archreview.request;

public enum RequestStatus {
    DRAFT,
    SUBMITTED,
    IN_REVIEW,
    CHANGES_REQUESTED,
    APPROVED,
    REJECTED;

    /** The submitter may edit the request details only in these states. */
    public boolean isEditableBySubmitter() {
        return this == DRAFT || this == CHANGES_REQUESTED;
    }

    public boolean isClosed() {
        return this == APPROVED || this == REJECTED;
    }
}
