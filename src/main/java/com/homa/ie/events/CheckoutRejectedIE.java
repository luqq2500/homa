package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import java.time.Instant;

/**
 * A paid checkout cannot become a reservation, and Payment refunds it in full at once (RES-12). {@code reason} is
 * SLOT_TAKEN, HOMEOWNER_BUSY or NOT_RESERVABLE.
 */
public record CheckoutRejectedIE(String eventId, Instant occurredAt, String checkoutId, String reason)
        implements ReservationIE {}
