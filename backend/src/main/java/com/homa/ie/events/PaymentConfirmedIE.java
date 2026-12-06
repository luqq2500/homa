package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The payment provider confirmed a payment for a checkout, and Homa holds it (RES-7). Only the first confirmed payment of a checkout counts (RES-11). */
public record PaymentConfirmedIE(UUID eventId, Instant occurredAt, String checkoutId, Money amount) implements IntegrationEvent {}
