package com.homa.support.domain;

/** A report is Open until Support resolves it. */
public enum ReportStatus {
    OPEN("Open"),
    RESOLVED("Resolved");

    private final String label;

    ReportStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
