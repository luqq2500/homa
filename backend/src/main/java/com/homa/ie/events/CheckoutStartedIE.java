package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A customer started checkout: Payment can take the payment for it, and keeps the platform fee shown at checkout (RES-6, RES-8, RES-24). */
public record CheckoutStartedIE(UUID eventId, Instant occurredAt, String checkoutId, String customerId, String providerId, Money total, int platformFeeBasisPoints) implements IntegrationEvent {}
