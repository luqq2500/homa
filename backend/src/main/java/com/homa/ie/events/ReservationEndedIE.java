package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A reservation ended without being completed: Withdrawn, Declined, Expired or Cancelled, and how the Total is shared between customer and provider (Money outcomes). Payment refunds and pays the fee, Chat closes the chat, Provider stops counting it, Support keeps it with its case. */
public record ReservationEndedIE(UUID eventId, Instant occurredAt, String reservationId, String customerId, String providerId, String status, String cause, Money refundToCustomer, Money earnedByProvider, boolean endedBeforeJobStart, TimeInterval jobTime, Instant protectionWindowEnd) implements IntegrationEvent {}
