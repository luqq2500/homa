package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A confirmed payment no longer fits, so Payment refunds it in full and tells the customer (RES-10, RES-11). */
public record CheckoutRejectedIE(UUID eventId, Instant occurredAt, String checkoutId, String customerId, String reason) implements IntegrationEvent {}
