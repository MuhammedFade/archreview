package com.archreview.common;

import java.util.List;

/** Thrown when a request is valid but the current state of the resource does not allow it. */
public class ConflictException extends RuntimeException {
    private final List<String> reasons;

    public ConflictException(String message) {
        this(message, List.of());
    }

    public ConflictException(String message, List<String> reasons) {
        super(message);
        this.reasons = List.copyOf(reasons);
    }

    public List<String> getReasons() {
        return reasons;
    }
}
