package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import java.time.Instant;

/** A homeowner started a checkout, priced at {@code amount} (RES-7). Payment waits for that amount to be paid. */
public record CheckoutStartedIE(String eventId, Instant occurredAt, String checkoutId, String homeownerId, Money amount)
        implements ReservationIE {}
