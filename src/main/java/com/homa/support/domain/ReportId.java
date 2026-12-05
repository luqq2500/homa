package com.homa.support.domain;

import java.util.UUID;

/** Names a report. */
public record ReportId(String value) {

    public ReportId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The report ID is required");
        }
    }

    public static ReportId generate() {
        return new ReportId(UUID.randomUUID().toString());
    }
}
