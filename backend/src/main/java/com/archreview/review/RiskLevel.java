package com.archreview.review;

public enum RiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public RiskLevel atLeast(RiskLevel floor) {
        return this.ordinal() >= floor.ordinal() ? this : floor;
    }
}
