package com.homa.reservation.domain;

import com.homa.kernel.Money;
import java.time.Duration;
import java.util.Objects;

/**
 * What a reservation was priced and checked against when the customer started the checkout: the provider's rate,
 * travel fee, acceptance policy, minimum notice and buffer, the helpers chosen, and Homa's values. It never changes
 * afterwards, so a later change to the provider's terms or Homa's values does not touch the reservation (P3, RES-9).
 */
public record ReservationTerms(
        Money hourlyRate,
        int helpers,
        Money travelFee,
        AcceptancePolicy acceptancePolicy,
        Duration minimumNotice,
        Duration buffer,
        HomaValues homa) {

    public ReservationTerms {
        Objects.requireNonNull(hourlyRate, "hourlyRate");
        if (helpers < 1) {
            throw new IllegalArgumentException("A reservation has at least one helper");
        }
        Objects.requireNonNull(travelFee, "travelFee");
        Objects.requireNonNull(acceptancePolicy, "acceptancePolicy");
        Objects.requireNonNull(minimumNotice, "minimumNotice");
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(homa, "homa");
    }

    /** The rate for every helper for every hour, rounded once to the sen (RES-7). */
    public Money hoursFee(Duration length) {
        return hourlyRate.times(Math.multiplyExact(length.toMinutes(), helpers), 60);
    }

    /** What the provider is paid when a customer cancels within 24 hours: one hour for every helper (CHANGE-5). */
    public Money baseCancellationFee() {
        return hoursFee(Duration.ofHours(1));
    }

    /** Hours Fee plus the travel fee (RES-7). */
    public Money total(Duration length) {
        return hoursFee(length).plus(travelFee);
    }
}
