package com.homa.payment.domain;

import com.homa.kernel.Money;
import java.util.Objects;

/** Money to send back to the customer: which payment it was taken in, and how much. */
public record Refund(PaymentReference payment, Money amount) {

    public Refund {
        Objects.requireNonNull(payment, "payment");
        Objects.requireNonNull(amount, "amount");
    }
}
