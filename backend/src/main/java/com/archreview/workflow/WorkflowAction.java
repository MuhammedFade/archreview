package com.archreview.workflow;

import com.archreview.request.RequestStatus;

public enum WorkflowAction {
    SUBMIT(RequestStatus.SUBMITTED),
    START_REVIEW(RequestStatus.IN_REVIEW),
    REQUEST_CHANGES(RequestStatus.CHANGES_REQUESTED),
    APPROVE(RequestStatus.APPROVED),
    REJECT(RequestStatus.REJECTED);

    private final RequestStatus target;

    WorkflowAction(RequestStatus target) {
        this.target = target;
    }

    public RequestStatus target() {
        return target;
    }

    public boolean requiresNote() {
        return this == REQUEST_CHANGES || this == REJECT;
    }
}
