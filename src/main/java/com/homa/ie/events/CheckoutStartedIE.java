package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import java.time.Instant;

/**
 * A customer started a checkout, priced at {@code amount} (RES-7). Payment waits for that amount to be paid, and only
 * the customer's Google or Apple account, such as {@code GOOGLE:1234}, may pay it.
 */
public record CheckoutStartedIE(
        String eventId, Instant occurredAt, String checkoutId, String customerId, String customerAccount, Money amount)
        implements ReservationIE {}
