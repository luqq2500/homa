package com.homa.payment.domain;

import com.homa.kernel.Money;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a customer pays for one checkout. Homa holds the payment from the moment the payment provider confirms it (RES-7).
 * When one checkout is paid twice, the first confirmed payment counts and the other is refunded in full (RES-11).
 */
public record Payment(
        String checkoutId, String customerId, String providerId, Money total, int platformFeeBasisPoints, List<Charge> charges) {

    /** One payment the payment provider confirmed. Only the first of a checkout counts; the rest are refunded. */
    public record Charge(String chargeId, Money amount, Instant confirmedAt, boolean counts) {}

    /** The result of a confirmation: the payment as it now stands, and whether this charge is the one that counts. */
    public record Confirmation(Payment payment, boolean counted) {}

    public Payment {
        charges = List.copyOf(charges);
    }

    /** A checkout was started: this is what the customer is to pay, and the platform fee shown at checkout (RES-8). */
    public static Payment due(String checkoutId, String customerId, String providerId, Money total, int platformFeeBasisPoints) {
        return new Payment(checkoutId, customerId, providerId, total, platformFeeBasisPoints, List.of());
    }

    public Confirmation confirm(String chargeId, Money amount, Instant at) {
        boolean counted = heldCharge().isEmpty();
        List<Charge> next = new ArrayList<>(charges);
        next.add(new Charge(chargeId, amount, at, counted));
        return new Confirmation(new Payment(checkoutId, customerId, providerId, total, platformFeeBasisPoints, next), counted);
    }

    /** The payment Homa holds: the first confirmed one. */
    public Optional<Charge> heldCharge() {
        return charges.stream().filter(Charge::counts).findFirst();
    }

    public boolean isHeld() {
        return heldCharge().isPresent();
    }
}
