package com.homa.support.domain;

import com.homa.support.domain.exception.SupportRuleViolation;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Support's decision to suspend a provider, after a confirmed Safety & Misconduct report or repeated cancellations or
 * no-shows. It lasts until Support lifts it (REPORT-10).
 */
public final class Suspension {

    private final ProviderId providerId;
    private final String reason;
    private final Instant suspendedAt;
    private Instant liftedAt;

    private Suspension(ProviderId providerId, String reason, Instant suspendedAt, Instant liftedAt) {
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        if (reason == null || reason.isBlank()) {
            throw new SupportRuleViolation("Say why the provider is suspended");
        }
        this.reason = reason.strip();
        this.suspendedAt = Objects.requireNonNull(suspendedAt, "suspendedAt");
        this.liftedAt = liftedAt;
    }

    public static Suspension of(ProviderId providerId, String reason, Instant now) {
        return new Suspension(providerId, reason, now, null);
    }

    /** Rebuilds a stored suspension. */
    public static Suspension restore(ProviderId providerId, String reason, Instant suspendedAt, Instant liftedAt) {
        return new Suspension(providerId, reason, suspendedAt, liftedAt);
    }

    /** Support lifts the suspension: the provider can be reserved again. */
    public void lift(Instant now) {
        if (liftedAt != null) {
            throw new SupportRuleViolation("This suspension was lifted already");
        }
        liftedAt = now;
    }

    /** True from the moment of the suspension until Support lifts it, however long that takes. */
    public boolean active() {
        return liftedAt == null;
    }

    public ProviderId providerId() {
        return providerId;
    }

    public String reason() {
        return reason;
    }

    public Instant suspendedAt() {
        return suspendedAt;
    }

    public Optional<Instant> liftedAt() {
        return Optional.ofNullable(liftedAt);
    }
}
