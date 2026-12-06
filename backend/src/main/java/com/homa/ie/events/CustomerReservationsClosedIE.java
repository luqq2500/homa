package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** None of a customer's reservations is open any more, so their account can be erased (CUS-7). */
public record CustomerReservationsClosedIE(UUID eventId, Instant occurredAt, String customerId) implements IntegrationEvent {}
