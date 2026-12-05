package com.homa.ie.events;

import com.homa.ie.port.PaymentIE;
import java.time.Instant;

/** The first payment of a checkout was confirmed and is held (RES-8, PAID-1). Later payments are refunded. */
public record PaymentConfirmedIE(String eventId, Instant occurredAt, String checkoutId, Instant confirmedAt)
        implements PaymentIE {}
