package com.homa.support.domain;

import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;

/**
 * What Support knows of a reservation, from Reservation's events: who the parties are, when the job is, when its
 * Protection Window ends and whether it ended before the job started. It is the ground a report stands on (REPORT-1).
 */
public record ReservationFacts(
        ReservationId reservationId,
        CustomerId customerId,
        String customerAccount,
        ProviderId providerId,
        String providerAccount,
        Instant jobStart,
        Instant protectionWindowEnd,
        boolean endedBeforeStart) {

    public ReservationFacts {
        Objects.requireNonNull(reservationId, "reservationId");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(customerAccount, "customerAccount");
        Objects.requireNonNull(providerId, "providerId");
        Objects.requireNonNull(providerAccount, "providerAccount");
        new TimeInterval(jobStart, protectionWindowEnd);
    }

    /** What the customer's account says once the customer was deleted: no one signs in with it. */
    public static final String ERASED_ACCOUNT = "ERASED";

    private static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");
    private static final Period RETENTION = Period.ofMonths(12);

    /** When a report about this reservation loses its words and photos: twelve months after the Protection Window ends. */
    public Instant personalDataExpiresAt() {
        return protectionWindowEnd.atZone(MALAYSIA).plus(RETENTION).toInstant();
    }

    /** The customer was deleted: their account is forgotten, so no one can sign in as them to this reservation. */
    public ReservationFacts withDeletedCustomer() {
        return new ReservationFacts(
                reservationId, customerId, ERASED_ACCOUNT, providerId, providerAccount, jobStart, protectionWindowEnd, endedBeforeStart);
    }

    /** The side a signed-in account speaks for in this reservation, if it is one of the parties. */
    public Optional<Party> partyOf(String account) {
        if (customerAccount.equals(account)) {
            return Optional.of(Party.CUSTOMER);
        }
        return providerAccount.equals(account) ? Optional.of(Party.PROVIDER) : Optional.empty();
    }

    /** From the job start until the Protection Window ends, and never for a reservation that ended before the job (REPORT-1). */
    public boolean reportableAt(Instant now) {
        return !endedBeforeStart && !now.isBefore(jobStart) && now.isBefore(protectionWindowEnd);
    }

    /** The reservation ended before its job started, so it has no Protection Window to report in. */
    public ReservationFacts endedBeforeTheJob() {
        return new ReservationFacts(
                reservationId, customerId, customerAccount, providerId, providerAccount, jobStart, protectionWindowEnd, true);
    }
}
