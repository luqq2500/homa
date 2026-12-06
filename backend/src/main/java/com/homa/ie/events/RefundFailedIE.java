package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import java.time.Instant;
import java.util.UUID;

/** A refund failed. It is sent once, so Support opens a case and handles it by hand (CNL-9). */
public record RefundFailedIE(UUID eventId, Instant occurredAt, String refundId, String checkoutId, String customerId, Money amount)
        implements IntegrationEvent {}
