package com.homa.feedback.domain;

import com.homa.feedback.domain.exception.RatingRuleViolation;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** What a customer or a provider thinks of Homa after a reservation: 1 to 5 stars and an optional comment (RATE-1). */
public final class HomaRating {

    public static final int MOST_STARS = 5;

    private final ReservationId reservationId;
    private final Party party;
    private final int stars;
    private String comment;
    private final Instant ratedAt;

    private HomaRating(ReservationId reservationId, Party party, int stars, String comment, Instant ratedAt) {
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.party = Objects.requireNonNull(party, "party");
        if (stars < 1 || stars > MOST_STARS) {
            throw new RatingRuleViolation("Rate Homa from 1 to " + MOST_STARS + " stars");
        }
        this.stars = stars;
        this.comment = comment == null || comment.isBlank() ? null : comment.strip();
        this.ratedAt = Objects.requireNonNull(ratedAt, "ratedAt");
    }

    static HomaRating give(ReservationId reservationId, Party party, int stars, String comment, Instant now) {
        return new HomaRating(reservationId, party, stars, comment, now);
    }

    /** A rating read back from storage. */
    public static HomaRating restore(
            ReservationId reservationId, Party party, int stars, String comment, Instant ratedAt) {
        return new HomaRating(reservationId, party, stars, comment, ratedAt);
    }

    /** The words are personal data and go when the customer's data is erased; the stars stay (Compliance). */
    void eraseComment() {
        comment = null;
    }

    public ReservationId reservationId() {
        return reservationId;
    }

    public Party party() {
        return party;
    }

    public int stars() {
        return stars;
    }

    public Optional<String> comment() {
        return Optional.ofNullable(comment);
    }

    public Instant ratedAt() {
        return ratedAt;
    }
}
