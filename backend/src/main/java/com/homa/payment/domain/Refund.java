package com.homa.payment.domain;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.RuleViolation;
import java.time.Instant;

/**
 * Money sent back to a customer. A refund is sent as soon as it is decided (CNL-7), and once: if it fails, Support
 * handles it by hand and Homa doesn't try again (CNL-9).
 */
public record Refund(String id, String checkoutId, String chargeId, Money amount, Reason reason, Status status, Instant decidedAt, Instant settledAt) {

    public enum Reason {
        /** Another payment for the same checkout, or for the same provider time, came first (RES-10, RES-11). */
        PAYMENT_DID_NOT_COUNT,
        /** The reservation ended and the customer gets money back (Money outcomes). */
        RESERVATION_ENDED
    }

    public enum Status {
        DECIDED,
        SENT,
        FAILED
    }

    public static Refund decide(String id, String checkoutId, String chargeId, Money amount, Reason reason, Instant at) {
        return new Refund(id, checkoutId, chargeId, amount, reason, Status.DECIDED, at, null);
    }

    public Refund sent(Instant at) {
        requireDecided();
        return new Refund(id, checkoutId, chargeId, amount, reason, Status.SENT, decidedAt, at);
    }

    public Refund failed(Instant at) {
        requireDecided();
        return new Refund(id, checkoutId, chargeId, amount, reason, Status.FAILED, decidedAt, at);
    }

    private void requireDecided() {
        if (status != Status.DECIDED) {
            throw new RuleViolation("CNL-9", "A refund is sent once; this one is " + status);
        }
    }
}
