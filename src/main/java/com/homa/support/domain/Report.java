package com.homa.support.domain;

import com.homa.support.domain.exception.SupportRuleViolation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a customer or a provider tells Support about a reservation: a Provider No Show, a Customer No Show, Property
 * Damage, Safety & Misconduct or Other. It can be made only from the job start until the Protection Window ends
 * (REPORT-1), in a category its filer may use (REPORT-2), with one category and a description, and a photo if there is
 * one (REPORT-3). The other side can answer it, and Support resolves it: a no-show is confirmed (REPORT-5, REPORT-8) and
 * the rest are settled case by case, with no payment from Homa (REPORT-9).
 *
 * <p>Two changes that arrive together are decided by the order they are recorded in: {@link #version()} is how the
 * store tells.
 */
public final class Report {

    /** What a description or an answer says once it was removed (Compliance: retention). */
    public static final String REMOVED = "Removed";

    private final ReportId id;
    private final ReservationId reservationId;
    private final Party filer;
    private final ReportCategory category;
    private String description;
    private Optional<Evidence> media;
    private final List<Answer> answers;
    private final Instant filedAt;
    private ReportStatus status;
    private String resolution;
    private Instant resolvedAt;
    private final long version;

    private Report(
            ReportId id,
            ReservationId reservationId,
            Party filer,
            ReportCategory category,
            String description,
            Optional<Evidence> media,
            List<Answer> answers,
            Instant filedAt,
            ReportStatus status,
            String resolution,
            Instant resolvedAt,
            long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.filer = Objects.requireNonNull(filer, "filer");
        this.category = Objects.requireNonNull(category, "category");
        this.description = Objects.requireNonNull(description, "description");
        this.media = Objects.requireNonNull(media, "media");
        this.answers = new ArrayList<>(answers);
        this.filedAt = Objects.requireNonNull(filedAt, "filedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.resolution = resolution;
        this.resolvedAt = resolvedAt;
        this.version = version;
    }

    /** {@code filer} files a report about the reservation {@code facts} describe, at {@code now}. */
    public static Report file(
            ReservationFacts facts,
            Party filer,
            ReportCategory category,
            String description,
            Optional<Evidence> media,
            Instant now) {
        requireACategory(category);
        requireReportableAt(facts, now);
        requireCategoryAllowed(filer, category);
        requireWhatHappened(category, description, media);
        return new Report(
                ReportId.generate(),
                facts.reservationId(),
                filer,
                category,
                description.strip(),
                media,
                List.of(),
                now,
                ReportStatus.OPEN,
                null,
                null,
                0);
    }

    private static void requireACategory(ReportCategory category) {
        if (category == null) {
            throw new SupportRuleViolation("A report needs a category");
        }
    }

    private static void requireReportableAt(ReservationFacts facts, Instant now) {
        if (facts.endedBeforeStart()) {
            throw new SupportRuleViolation("This reservation ended before the job started, so there is nothing to report");
        }
        if (!facts.reportableAt(now)) {
            throw new SupportRuleViolation(
                    "A report can be made from the job start until the Protection Window ends");
        }
    }

    private static void requireCategoryAllowed(Party filer, ReportCategory category) {
        if (!category.allowedFor(filer)) {
            throw new SupportRuleViolation("A " + filer.name().toLowerCase() + " cannot report a " + category.label());
        }
    }

    private static void requireWhatHappened(ReportCategory category, String description, Optional<Evidence> media) {
        if (description == null || description.isBlank()) {
            throw new SupportRuleViolation("A report needs a description");
        }
        if (category == ReportCategory.CUSTOMER_NO_SHOW
                && !media.flatMap(Evidence::location).isPresent()) {
            throw new SupportRuleViolation("A Customer No Show needs a photo taken at the address and its location");
        }
    }

    /** Rebuilds a stored report. */
    public static Report restore(
            ReportId id,
            ReservationId reservationId,
            Party filer,
            ReportCategory category,
            String description,
            Optional<Evidence> media,
            List<Answer> answers,
            Instant filedAt,
            ReportStatus status,
            String resolution,
            Instant resolvedAt,
            long version) {
        return new Report(
                id, reservationId, filer, category, description, media, answers, filedAt, status, resolution, resolvedAt, version);
    }

    /** The other side answers an open report, with a photo and its location if it has them (REPORT-5). */
    public void answer(Party by, String text, Optional<Evidence> evidence, Instant now) {
        requireOpen("answered");
        if (by == filer) {
            throw new SupportRuleViolation("A report is answered by the other side");
        }
        answers.add(new Answer(by, text, evidence, now));
    }

    /** Support settles an open report case by case; Homa pays nothing for it (REPORT-9). */
    public void resolve(String resolution, Instant now) {
        requireOpen("resolved");
        if (resolution == null || resolution.isBlank()) {
            throw new SupportRuleViolation("Say how the report was resolved");
        }
        this.status = ReportStatus.RESOLVED;
        this.resolution = resolution.strip();
        this.resolvedAt = now;
    }

    /**
     * Support confirms the no-show the report is about, and the report is resolved with it (REPORT-5, REPORT-8). It
     * returns the side that did not come.
     */
    public Party confirmNoShow(Instant now) {
        if (!category.noShow()) {
            throw new SupportRuleViolation("Only a no-show can be confirmed. This report is " + category.label());
        }
        resolve("Confirmed", now);
        return category == ReportCategory.PROVIDER_NO_SHOW ? Party.PROVIDER : Party.CUSTOMER;
    }

    /**
     * Twelve months after the reservation's Protection Window ended ({@code personalDataExpiresAt}), a resolved report's
     * description, answers and photos are removed. Its category, status and resolution stay. An open report is kept
     * whole until it is resolved. True when something was removed now (Compliance: retention).
     */
    public boolean anonymise(Instant now, Instant personalDataExpiresAt) {
        if (status != ReportStatus.RESOLVED || now.isBefore(personalDataExpiresAt)) {
            return false;
        }
        return removeContent();
    }

    /** The customer's account was deleted: what a resolved report says is removed at once. An open report is kept. */
    public boolean anonymiseForDeletedCustomer() {
        return status == ReportStatus.RESOLVED && removeContent();
    }

    public boolean isAnonymised() {
        return REMOVED.equals(description);
    }

    private boolean removeContent() {
        if (isAnonymised()) {
            return false;
        }
        description = REMOVED;
        media = Optional.empty();
        answers.replaceAll(answer -> new Answer(answer.by(), REMOVED, Optional.empty(), answer.at()));
        return true;
    }

    private void requireOpen(String what) {
        if (status != ReportStatus.OPEN) {
            throw new SupportRuleViolation("Only an open report can be " + what + ". This one is " + status.label());
        }
    }

    public ReportId id() {
        return id;
    }

    public ReservationId reservationId() {
        return reservationId;
    }

    public Party filer() {
        return filer;
    }

    public ReportCategory category() {
        return category;
    }

    public String description() {
        return description;
    }

    public Optional<Evidence> media() {
        return media;
    }

    /** Every photo the report and its answers still hold. */
    public List<String> photos() {
        List<String> held = new ArrayList<>();
        media.map(Evidence::photo).ifPresent(held::add);
        answers.forEach(answer -> answer.evidence().map(Evidence::photo).ifPresent(held::add));
        return held;
    }

    public List<Answer> answers() {
        return List.copyOf(answers);
    }

    public Instant filedAt() {
        return filedAt;
    }

    public ReportStatus status() {
        return status;
    }

    public Optional<String> resolution() {
        return Optional.ofNullable(resolution);
    }

    public Optional<Instant> resolvedAt() {
        return Optional.ofNullable(resolvedAt);
    }

    public long version() {
        return version;
    }
}
