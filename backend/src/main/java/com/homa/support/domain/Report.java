package com.homa.support.domain;

import com.homa.support.domain.exception.RuleViolation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A report made during a reservation's Protection Window (RPT-1) with one category the filer is allowed (RPT-2), one
 * description and optional media (RPT-3). The other side can answer (RPT-5). Support resolves it by choosing an outcome
 * (SUP-5): a no-show can be confirmed (RPT-5, RPT-9); any other report is resolved case by case, and Homa doesn't pay for
 * property damage (RPT-11).
 */
public record Report(
        String id,
        String reservationId,
        String customerId,
        String providerId,
        Side filedBy,
        Category category,
        String description,
        List<String> media,
        Instant filedAt,
        List<Answer> answers,
        Outcome outcome,
        Instant resolvedAt) {

    public enum Side {
        CUSTOMER,
        PROVIDER
    }

    public enum Category {
        PROVIDER_NO_SHOW(Set.of(Side.CUSTOMER)),
        CUSTOMER_NO_SHOW(Set.of(Side.PROVIDER)),
        PROPERTY_DAMAGE(Set.of(Side.CUSTOMER, Side.PROVIDER)),
        SAFETY_AND_MISCONDUCT(Set.of(Side.CUSTOMER, Side.PROVIDER)),
        OTHER(Set.of(Side.CUSTOMER, Side.PROVIDER));

        private final Set<Side> allowedFor;

        Category(Set<Side> allowedFor) {
            this.allowedFor = allowedFor;
        }

        boolean allows(Side filer) {
            return allowedFor.contains(filer);
        }
    }

    public enum Outcome {
        /** Support confirmed the no-show (RPT-5, RPT-9). */
        NO_SHOW_CONFIRMED,
        /** Support did not confirm the no-show. */
        NO_SHOW_NOT_CONFIRMED,
        /** Support resolved it case by case (RPT-11). */
        RESOLVED
    }

    public record Answer(Side by, String text, List<String> media, Instant answeredAt) {

        public Answer {
            media = List.copyOf(media);
        }
    }

    public Report {
        media = List.copyOf(media);
        answers = List.copyOf(answers);
    }

    /**
     * Files a report. {@code mediaIsLive} says whether every item of media was taken in the Homa app, with its location and
     * time (Live media): a Customer No Show needs live media (RPT-9).
     */
    public static Report file(
            String id, ReservationFacts reservation, Side filer, Category category, String description, List<String> media, boolean mediaIsLive, Instant now) {
        requireDuringProtectionWindow(reservation, now);
        requireAllowedFor(category, filer);
        requireDescription(description);
        requireLiveMediaForCustomerNoShow(category, media, mediaIsLive);
        return new Report(id, reservation.reservationId(), reservation.customerId(), reservation.providerId(), filer, category, description, media, now, List.of(), null, null);
    }

    private static void requireDuringProtectionWindow(ReservationFacts reservation, Instant now) {
        if (reservation.hasEnded() || !reservation.protectionWindow().contains(now)) {
            throw new RuleViolation("RPT-1", "A report is made during the Protection Window " + reservation.protectionWindow());
        }
    }

    private static void requireAllowedFor(Category category, Side filer) {
        if (!category.allows(filer)) {
            throw new RuleViolation("RPT-2", category + " can't be reported by the " + filer);
        }
    }

    private static void requireDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new RuleViolation("RPT-3", "A report has a category and a description");
        }
    }

    private static void requireLiveMediaForCustomerNoShow(Category category, List<String> media, boolean mediaIsLive) {
        if (category == Category.CUSTOMER_NO_SHOW && (media.isEmpty() || !mediaIsLive)) {
            throw new RuleViolation("RPT-9", "A Customer No Show needs live media taken at the address");
        }
    }

    public Side otherSide() {
        return filedBy == Side.CUSTOMER ? Side.PROVIDER : Side.CUSTOMER;
    }

    public boolean isOpen() {
        return outcome == null;
    }

    /** The other side answers; to a Provider No Show the provider can answer with live media taken at the address (RPT-5). */
    public Report answer(Side by, String text, List<String> answerMedia, boolean mediaIsLive, Instant now) {
        requireOpenToAnswers(by);
        requireLiveAnswerMediaForProviderNoShow(answerMedia, mediaIsLive);
        List<Answer> next = new ArrayList<>(answers);
        next.add(new Answer(by, text, answerMedia, now));
        return new Report(id, reservationId, customerId, providerId, filedBy, category, description, media, filedAt, next, null, null);
    }

    private void requireOpenToAnswers(Side by) {
        if (!isOpen()) {
            throw new RuleViolation("RPT-5", "A resolved report can't be answered");
        }
        if (by != otherSide()) {
            throw new RuleViolation("RPT-5", "The other side answers a report, not the side that filed it");
        }
    }

    private void requireLiveAnswerMediaForProviderNoShow(List<String> answerMedia, boolean mediaIsLive) {
        if (category == Category.PROVIDER_NO_SHOW && !answerMedia.isEmpty() && !mediaIsLive) {
            throw new RuleViolation("RPT-5", "An answer to a Provider No Show uses live media taken at the address");
        }
    }

    /** Support resolves a report by choosing its outcome (SUP-5). A no-show is confirmed or not; any other report is resolved case by case (RPT-11). */
    public Report resolve(Outcome chosen, Instant now) {
        if (!isOpen()) {
            throw new RuleViolation("SUP-5", "A report is resolved once");
        }
        requireOutcomeFitsCategory(chosen);
        return new Report(id, reservationId, customerId, providerId, filedBy, category, description, media, filedAt, answers, chosen, now);
    }

    private void requireOutcomeFitsCategory(Outcome chosen) {
        boolean noShow = category == Category.PROVIDER_NO_SHOW || category == Category.CUSTOMER_NO_SHOW;
        if (noShow == (chosen == Outcome.RESOLVED)) {
            throw new RuleViolation("RPT-11", "A no-show is confirmed or not; any other report is resolved case by case");
        }
    }

    /** What Reservation applies, as the integration event says it (RPT-6, RPT-7, RPT-10, RPT-11). */
    public String outcomeCode() {
        if (outcome == Outcome.NO_SHOW_CONFIRMED) {
            return category == Category.PROVIDER_NO_SHOW ? "PROVIDER_NO_SHOW_CONFIRMED" : "CUSTOMER_NO_SHOW_CONFIRMED";
        }
        return "OTHER";
    }
}
