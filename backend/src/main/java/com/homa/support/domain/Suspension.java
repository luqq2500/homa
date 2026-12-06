package com.homa.support.domain;

import com.homa.support.domain.exception.RuleViolation;
import java.time.Instant;

/**
 * Support can suspend a provider only after a customer has reported it and Support has resolved that report, whatever the
 * outcome (RPT-12). Support can lift it at any time, and it lasts until lifted (RPT-12, SUP-6).
 */
public record Suspension(String id, String providerId, String reportId, Instant suspendedAt, Instant liftedAt) {

    public static Suspension suspend(String id, String providerId, Report report, Instant now) {
        if (report.filedBy() != Report.Side.CUSTOMER) {
            throw new RuleViolation("RPT-12", "A provider is suspended after a customer's report, and a provider's own report doesn't count");
        }
        if (!report.providerId().equals(providerId)) {
            throw new RuleViolation("RPT-12", "The report is about provider " + report.providerId() + ", not " + providerId);
        }
        if (report.isOpen()) {
            throw new RuleViolation("RPT-12", "The customer's report is still open: resolve it first");
        }
        return new Suspension(id, providerId, report.id(), now, null);
    }

    public boolean isActive() {
        return liftedAt == null;
    }

    public Suspension lift(Instant now) {
        if (!isActive()) {
            throw new RuleViolation("RPT-12", "This suspension was already lifted");
        }
        return new Suspension(id, providerId, reportId, suspendedAt, now);
    }
}
