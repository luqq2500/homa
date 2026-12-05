package com.homa.reservation.domain;

import com.homa.kernel.Money;
import java.util.Objects;

/**
 * What an ended reservation pays out: what the customer gets back, and what the provider earns. Reservation decides
 * them and Payment carries them out, so the two together are always the Total.
 */
public record MoneyOutcome(Money customerRefund, Money providerEarning) {

    public MoneyOutcome {
        Objects.requireNonNull(customerRefund, "customerRefund");
        Objects.requireNonNull(providerEarning, "providerEarning");
    }

    /** The customer gets everything back and the provider earns nothing. */
    public static MoneyOutcome fullRefund(Money total) {
        return new MoneyOutcome(total, Money.ofSen(0));
    }

    public Money total() {
        return customerRefund.plus(providerEarning);
    }
}
