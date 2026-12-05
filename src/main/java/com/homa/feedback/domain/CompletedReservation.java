package com.homa.feedback.domain;

import com.homa.feedback.domain.exception.RatingRuleViolation;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A reservation whose job was marked Completed, which is when its customer and its provider can each rate Homa, once
 * (RATE-1). Feedback knows a reservation only from the moment it is Completed, so there is no rating before then. The
 * ratings are seen only by Homa's staff (RATE-2).
 */
public final class CompletedReservation {

    private final ReservationId id;
    private final CustomerId customerId;
    private String customerAccount;
    private final String providerAccount;
    private final Instant completedAt;
    private final Map<Party, HomaRating> ratings = new EnumMap<>(Party.class);

    private CompletedReservation(
            ReservationId id,
            CustomerId customerId,
            String customerAccount,
            String providerAccount,
            Instant completedAt,
            List<HomaRating> ratings) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.customerAccount = customerAccount;
        this.providerAccount = Objects.requireNonNull(providerAccount, "providerAccount");
        this.completedAt = Objects.requireNonNull(completedAt, "completedAt");
        ratings.forEach(rating -> this.ratings.put(rating.party(), rating));
    }

    /** {@code customerAccount} is absent when the customer's data was erased before the job was marked Completed. */
    public static CompletedReservation completed(
            ReservationId id, CustomerId customerId, String customerAccount, String providerAccount, Instant completedAt) {
        return new CompletedReservation(id, customerId, customerAccount, providerAccount, completedAt, List.of());
    }

    /** A completed reservation read back from storage. */
    public static CompletedReservation restore(
            ReservationId id,
            CustomerId customerId,
            String customerAccount,
            String providerAccount,
            Instant completedAt,
            List<HomaRating> ratings) {
        return new CompletedReservation(id, customerId, customerAccount, providerAccount, completedAt, ratings);
    }

    /** Which side of this reservation the signed-in account is, if it is one of them. */
    public Optional<Party> partyOf(String account) {
        if (account != null && account.equals(customerAccount)) {
            return Optional.of(Party.CUSTOMER);
        }
        return account != null && account.equals(providerAccount) ? Optional.of(Party.PROVIDER) : Optional.empty();
    }

    /** The customer or the provider rates Homa once for this reservation (RATE-1). */
    public HomaRating rate(Party party, int stars, String comment, Instant now) {
        if (ratings.containsKey(party)) {
            throw new RatingRuleViolation("You have rated Homa for this reservation already");
        }
        HomaRating rating = HomaRating.give(id, party, stars, comment, now);
        ratings.put(party, rating);
        return rating;
    }

    /** The customer's data was erased: their account and the words of their rating go, the stars stay (Compliance). */
    public void eraseCustomer() {
        customerAccount = null;
        HomaRating rating = ratings.get(Party.CUSTOMER);
        if (rating != null) {
            rating.eraseComment();
        }
    }

    public ReservationId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public Optional<String> customerAccount() {
        return Optional.ofNullable(customerAccount);
    }

    public String providerAccount() {
        return providerAccount;
    }

    public Instant completedAt() {
        return completedAt;
    }

    public List<HomaRating> ratings() {
        return List.copyOf(ratings.values());
    }
}
