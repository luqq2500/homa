package com.homa.payment.domain;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What a customer owes for one checkout, and what Homa holds of it. The first confirmed payment counts and the money
 * is held from then on (RES-13, PAID-1). A checkout can be paid more than once, such as a card retry and a bank payment,
 * and every later confirmed payment is refunded in full at once. When the checkout cannot become a reservation, or the
 * reservation ends before the job, the held money goes back to the customer.
 *
 * <p>Two confirmations that arrive together are decided by the order they are recorded in: {@link #version()} is how
 * the store tells, so the second finds the payment as the first left it.
 */
public final class Payment {

    private final CheckoutId checkoutId;
    private final String customerAccount;
    private final Money amount;
    private PaymentStatus status;
    private final Set<PaymentReference> confirmed;
    private PaymentReference counted;
    private Instant confirmedAt;
    private final long version;

    private Payment(
            CheckoutId checkoutId,
            String customerAccount,
            Money amount,
            PaymentStatus status,
            Set<PaymentReference> confirmed,
            PaymentReference counted,
            Instant confirmedAt,
            long version) {
        this.checkoutId = Objects.requireNonNull(checkoutId, "checkoutId");
        if (customerAccount == null || customerAccount.isBlank()) {
            throw new IllegalArgumentException("The customer's Google or Apple account is required");
        }
        this.customerAccount = customerAccount;
        this.amount = Objects.requireNonNull(amount, "amount");
        if (amount.sen() == 0) {
            throw new IllegalArgumentException("A checkout to pay is for more than nothing");
        }
        this.status = Objects.requireNonNull(status, "status");
        this.confirmed = new LinkedHashSet<>(confirmed);
        this.counted = counted;
        this.confirmedAt = confirmedAt;
        this.version = version;
    }

    /** A checkout that started, and now waits for its customer to pay {@code amount}. */
    public static Payment expect(CheckoutId checkoutId, String customerAccount, Money amount) {
        return new Payment(checkoutId, customerAccount, amount, PaymentStatus.AWAITING_PAYMENT, Set.of(), null, null, 0);
    }

    /** Rebuilds a stored payment. {@code confirmed} is every confirmed payment, counted or refunded. */
    public static Payment restore(
            CheckoutId checkoutId,
            String customerAccount,
            Money amount,
            PaymentStatus status,
            Set<PaymentReference> confirmed,
            PaymentReference counted,
            Instant confirmedAt,
            long version) {
        return new Payment(checkoutId, customerAccount, amount, status, confirmed, counted, confirmedAt, version);
    }

    /** Fails unless the checkout still waits for a payment: one that is paid, or was refunded, takes no more. */
    public void ensureAwaitingPayment() {
        if (status != PaymentStatus.AWAITING_PAYMENT) {
            throw new PaymentRuleViolation("This checkout is not waiting for a payment. It is " + status.label());
        }
    }

    /**
     * The payment provider confirmed the payment {@code reference} at {@code at}. The first one for the checkout
     * counts and is held. A later one is for the same checkout paid again, so it is to be refunded in full at once.
     */
    public Confirmation confirm(PaymentReference reference, Instant at) {
        if (confirmed.contains(reference)) {
            return Confirmation.ALREADY_RECORDED;
        }
        confirmed.add(reference);
        if (status != PaymentStatus.AWAITING_PAYMENT) {
            return Confirmation.REFUND_AT_ONCE;
        }
        status = PaymentStatus.HELD;
        counted = reference;
        confirmedAt = at;
        return Confirmation.COUNTED;
    }

    /** Sends the held money back to the customer in full. Only a held payment can be refunded. */
    public Refund refundInFull() {
        return refund(amount);
    }

    /**
     * Sends {@code part} of the held money back to the customer now (CHANGE-7). When it is less than all of it, the
     * rest is the provider's earning, which is paid out when the Protection Window ends (PAID-4). Only a held payment can
     * be refunded, and only once.
     */
    public Refund refund(Money part) {
        if (status != PaymentStatus.HELD) {
            throw new PaymentRuleViolation("Only a held payment can be refunded. This one is " + status.label());
        }
        if (part.sen() == 0 || part.compareTo(amount) > 0) {
            throw new PaymentRuleViolation("A refund is for more than nothing and no more than the " + amount + " held");
        }
        status = part.equals(amount) ? PaymentStatus.REFUNDED : PaymentStatus.PARTLY_REFUNDED;
        return new Refund(counted, part);
    }

    /** True while Homa holds the customer's money (PAID-1). */
    public boolean held() {
        return status == PaymentStatus.HELD;
    }

    public CheckoutId checkoutId() {
        return checkoutId;
    }

    public String customerAccount() {
        return customerAccount;
    }

    public Money amount() {
        return amount;
    }

    public PaymentStatus status() {
        return status;
    }

    /** Every payment the provider confirmed for this checkout, the counted one and the ones refunded. */
    public Set<PaymentReference> confirmed() {
        return Set.copyOf(confirmed);
    }

    /** The payment that counts, once there is one. */
    public Optional<PaymentReference> counted() {
        return Optional.ofNullable(counted);
    }

    public Optional<Instant> confirmedAt() {
        return Optional.ofNullable(confirmedAt);
    }

    public long version() {
        return version;
    }
}
