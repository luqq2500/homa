package com.homa.reservation.domain;

import com.homa.kernel.Money;

/** How a reservation's Total is shared: what the customer is refunded and what the provider earns, which always add up (Money outcomes). */
public record MoneyOutcome(Money refundToCustomer, Money earnedByProvider) {

    public static MoneyOutcome fullRefund(Money total) {
        return new MoneyOutcome(total, Money.ofSen(0));
    }

    /** The customer pays the provider a fee and gets the rest back. */
    public static MoneyOutcome customerPays(Money total, Money fee) {
        return new MoneyOutcome(total.minus(fee), fee);
    }

    /** The provider earns the whole Total (RES-18). */
    public static MoneyOutcome fullPayout(Money total) {
        return new MoneyOutcome(Money.ofSen(0), total);
    }

    public Money total() {
        return refundToCustomer.plus(earnedByProvider);
    }
}
