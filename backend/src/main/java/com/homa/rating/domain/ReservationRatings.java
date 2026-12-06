package com.homa.rating.domain;

import com.homa.rating.domain.exception.RuleViolation;
import java.time.Instant;

/**
 * What the customer and the provider each think of Homa after a reservation is Completed: 1 to 5 stars and an optional
 * comment, once each (RATE-1). Only Homa reads them (RATE-2).
 */
public record ReservationRatings(String reservationId, String customerId, String providerId, Rating byCustomer, Rating byProvider) {

    public enum Side {
        CUSTOMER,
        PROVIDER
    }

    public record Rating(int stars, String comment, Instant ratedAt) {}

    /** A reservation is Completed: both sides can now rate Homa (RATE-1). Ratings exist only for a Completed reservation. */
    public static ReservationRatings forCompleted(String reservationId, String customerId, String providerId) {
        return new ReservationRatings(reservationId, customerId, providerId, null, null);
    }

    public ReservationRatings rate(Side side, int stars, String comment, Instant now) {
        if (stars < 1 || stars > 5) {
            throw new RuleViolation("RATE-1", "Homa is rated 1 to 5 stars");
        }
        if (ratingOf(side) != null) {
            throw new RuleViolation("RATE-1", "The " + side + " already rated Homa for this reservation");
        }
        Rating rating = new Rating(stars, comment, now);
        return side == Side.CUSTOMER
                ? new ReservationRatings(reservationId, customerId, providerId, rating, byProvider)
                : new ReservationRatings(reservationId, customerId, providerId, byCustomer, rating);
    }

    public Rating ratingOf(Side side) {
        return side == Side.CUSTOMER ? byCustomer : byProvider;
    }
}
